package dev.hemicraft.client.compat.jei;

import mezz.jei.api.ingredients.subtypes.UidContext;
import dev.hemicraft.energy.item.ElectricItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import org.jspecify.annotations.Nullable;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.entity.player.Player;
import dev.hemicraft.client.compat.TerminalRecipes;
import dev.hemicraft.client.screen.TerminalScreen;
import dev.hemicraft.logistics.terminal.TerminalContent;
import dev.hemicraft.logistics.terminal.TerminalMenu;
import mezz.jei.api.gui.builder.IClickableIngredientFactory;
import mezz.jei.api.runtime.IClickableIngredient;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import java.util.Optional;
import dev.hemicraft.processing.plant.PlantContent;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import dev.hemicraft.redstone.RedstoneContent;
import net.minecraft.world.item.ItemStack;
import java.util.stream.IntStream;
import dev.hemicraft.redstone.bench.ProjectBenchMenu;
import dev.hemicraft.machine.MachineMenu;
import dev.hemicraft.logistics.crafting.AutoCrafterBlockEntity;
import dev.hemicraft.client.screen.FilterScreen;
import dev.hemicraft.HeMiCraft;
import dev.hemicraft.client.compat.ExtraRecipeViews;
import dev.hemicraft.client.compat.MachineRecipeViews;
import dev.hemicraft.client.compat.RecipeViewerHooks;
import dev.hemicraft.energy.EnergyContent;
import dev.hemicraft.logistics.LogisticsContent;
import dev.hemicraft.machine.recipe.MachineRecipe;
import dev.hemicraft.machine.recipe.MachineRecipeKind;
import dev.hemicraft.processing.ProcessingContent;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.runtime.IJeiRuntime;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.types.IRecipeHolderType;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import net.minecraft.client.renderer.Rect2i;
import dev.hemicraft.client.screen.MachineScreen;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;

/**
 * JEI integration: one category per machine recipe kind, the electric machines as smelting stations, and (ADR-0035)
 * categories for canning, recycling, refining, fuels and the mass fabricator, facade crafting and information pages.
 */
@JeiPlugin
public final class HCJeiPlugin implements IModPlugin {
	private static final Map<MachineRecipeKind, IRecipeHolderType<MachineRecipe>> TYPES = new EnumMap<>(MachineRecipeKind.class);
	private static final Map<ExtraRecipeViews.Category, IRecipeType<ExtraRecipeViews.View>> EXTRA_TYPES = new EnumMap<>(ExtraRecipeViews.Category.class);

	static {
		for (MachineRecipeKind kind : MachineRecipeKind.values()) {
			TYPES.put(kind, IRecipeHolderType.create(kind.type()));
		}
		for (ExtraRecipeViews.Category category : ExtraRecipeViews.Category.values()) {
			EXTRA_TYPES.put(category, IRecipeType.create(HeMiCraft.id(category.id()), ExtraRecipeViews.View.class));
		}
	}

	@Override
	public Identifier getPluginUid() {
		return HeMiCraft.id("jei_plugin");
	}

	@Override
	public void registerItemSubtypes(ISubtypeRegistration registration) {
		registration.registerFromDataComponentTypes(LogisticsContent.FACADE, LogisticsContent.FACADE_BLOCK);
		registration.registerFromDataComponentTypes(LogisticsContent.PAINTBRUSH, LogisticsContent.PIPE_COLOR);
		// the empty and the charged item side by side, as in the creative tab; recipes take either
		for (Item item : BuiltInRegistries.ITEM) {
			if (item instanceof ElectricItem electric) {
				registration.registerSubtypeInterpreter(item, (stack, context) -> context == UidContext.Ingredient
					&& electric.getStoredEnergy(stack) >= electric.capacity() ? "charged" : null);
			}
		}
	}

	@Override
	public void registerCategories(IRecipeCategoryRegistration registration) {
		IGuiHelper gui = registration.getJeiHelpers().getGuiHelper();
		TYPES.forEach((kind, type) -> registration.addRecipeCategories(new MachineRecipeCategory(type, kind, gui)));
		EXTRA_TYPES.forEach((category, type) -> registration.addRecipeCategories(new ExtraRecipeCategory(type, category, gui)));
	}

	@Override
	public void registerRecipes(IRecipeRegistration registration) {
		int total = 0;
		for (Map.Entry<MachineRecipeKind, IRecipeHolderType<MachineRecipe>> entry : TYPES.entrySet()) {
			var recipes = MachineRecipeViews.recipes(entry.getKey());
			registration.addRecipes(entry.getValue(), recipes);
			total += recipes.size();
		}
		HeMiCraft.LOGGER.info("Registered {} machine recipes with JEI", total);
		EXTRA_TYPES.forEach((category, type) -> registration.addRecipes(type, ExtraRecipeViews.views(category)));
		registration.addRecipes(RecipeTypes.CRAFTING, ExtraRecipeViews.facadeRecipes());
		ExtraRecipeViews.infoPages().forEach((item, key) -> registration.addIngredientInfo(item, Component.translatable(key)));
	}

	@Override
	public void registerGuiHandlers(IGuiHandlerRegistration registration) {
		registration.addGuiContainerHandler(MachineScreen.class, new IGuiContainerHandler<MachineScreen>() {
			@Override
			public List<Rect2i> getGuiExtraAreas(MachineScreen screen) {
				return screen.sidesArea() == null ? List.of() : List.of(screen.sidesArea());
			}
		});
		registration.addGuiContainerHandler(TerminalScreen.class, new IGuiContainerHandler<TerminalScreen>() {
			@Override
			public Optional<? extends IClickableIngredient<?>> getClickableIngredientUnderMouse(IClickableIngredientFactory factory, TerminalScreen screen, double x,
					double y) {
				TerminalScreen.Entry entry = screen.entry(x, y);
				return entry == null ? Optional.empty() : factory.createBuilder(entry.stack()).buildWithArea(screen.area(x, y));
			}
		});
		registration.addGhostIngredientHandler(FilterScreen.class, new IGhostIngredientHandler<>() {
			@Override
			public <I> List<Target<I>> getTargetsTyped(FilterScreen screen, ITypedIngredient<I> ingredient, boolean doStart) {
				return ingredient.getItemStack().<List<Target<I>>>map(stack -> IntStream.range(0, screen.getMenu().size())
					.<Target<I>>mapToObj(slot -> new FilterTarget<>(screen, slot, stack)).toList()).orElse(List.of());
			}

			@Override
			public void onComplete() {
			}
		});
	}

	private record FilterTarget<I>(FilterScreen screen, int slot, ItemStack stack) implements IGhostIngredientHandler.Target<I> {
		@Override
		public Rect2i getArea() {
			return screen.area(slot);
		}

		@Override
		public void accept(I ingredient) {
			screen.set(slot, stack);
		}
	}

	/** The plus button lays a recipe out in the project bench, also from its store, or in the auto crafter. */
	@Override
	public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
		registration.addRecipeTransferHandler(ProjectBenchMenu.class, RedstoneContent.PROJECT_BENCH_MENU, RecipeTypes.CRAFTING, 0, 9,
			ProjectBenchMenu.STORE_START, ProjectBenchMenu.PLAYER_END - ProjectBenchMenu.STORE_START);
		registration.addRecipeTransferHandler(MachineMenu.class, LogisticsContent.AUTO_CRAFTER_MENU, RecipeTypes.CRAFTING, 0, AutoCrafterBlockEntity.GRID,
			LogisticsContent.AUTO_CRAFTER_LAYOUT.size(), 36);
		registration.addRecipeTransferHandler(new TerminalTransfer(registration.getTransferHelper()), RecipeTypes.CRAFTING);
	}

	/** Takes the ingredients from everything the terminal reaches. */
	private record TerminalTransfer(IRecipeTransferHandlerHelper helper) implements IRecipeTransferHandler<TerminalMenu, RecipeHolder<CraftingRecipe>> {
		@Override
		public Class<TerminalMenu> getContainerClass() {
			return TerminalMenu.class;
		}

		@Override
		public Optional<MenuType<TerminalMenu>> getMenuType() {
			return Optional.of(TerminalContent.TERMINAL_MENU);
		}

		@Override
		public IRecipeType<RecipeHolder<CraftingRecipe>> getRecipeType() {
			return RecipeTypes.CRAFTING;
		}

		@Override
		public @Nullable IRecipeTransferError transferRecipe(TerminalMenu menu, RecipeHolder<CraftingRecipe> recipe, IRecipeSlotsView slots, Player player,
				boolean maxTransfer, boolean doTransfer) {
			List<IRecipeSlotView> cells = slots.getSlotViews(RecipeIngredientRole.INPUT);
			TerminalRecipes.Layout layout = TerminalRecipes.choose(menu, cells.stream().map(cell -> cell.getItemStacks().toList()).toList());
			if (!layout.missing().isEmpty()) {
				return helper.createUserErrorForMissingSlots(Component.translatable(TerminalRecipes.MISSING), layout.missing().stream().map(cells::get).toList());
			}
			if (doTransfer) {
				layout.send(menu);
			}
			return null;
		}
	}

	@Override
	public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
		TYPES.forEach((kind, type) -> registration.addCraftingStation(type, MachineRecipeViews.machine(kind), PlantContent.PLANT.block()));
		registration.addCraftingStation(RecipeTypes.CRAFTING, RedstoneContent.PROJECT_BENCH, LogisticsContent.AUTO_CRAFTER.block(),
			TerminalContent.TERMINAL);
		registration.addCraftingStation(RecipeTypes.SMELTING, ProcessingContent.ELECTRIC_FURNACE.block(),
			ProcessingContent.INDUCTION_FURNACE.block());
		EXTRA_TYPES.forEach((category, type) -> registration.addCraftingStation(type, category.machine()));
		registration.addCraftingStation(EXTRA_TYPES.get(ExtraRecipeViews.Category.RECYCLING), PlantContent.PLANT.block());
		registration.addCraftingStation(RecipeTypes.SMELTING, PlantContent.PLANT.block());
		// the generator burns furnace fuel (a quarter of the burn time at 10 EU/t)
		registration.addCraftingStation(RecipeTypes.SMELTING_FUEL, EnergyContent.GENERATOR.block());
	}

	@Override
	public void onRuntimeAvailable(IJeiRuntime runtime) {
		RecipeViewerHooks.showCategory = id -> {
			var type = runtime.getJeiHelpers().getRecipeType(id);
			type.ifPresent(found -> runtime.getGuiRuntime().getRecipesGui().showTypes(List.of(found)));
			return type.isPresent();
		};
		RecipeViewerHooks.showItem = (stack, uses) -> {
			// what a machine does, not the block tags it belongs to
			RecipeIngredientRole role = !uses ? RecipeIngredientRole.OUTPUT
				: MachineRecipeViews.hasRecipes(Block.byItem(stack.getItem())) ? RecipeIngredientRole.CRAFTING_STATION : RecipeIngredientRole.INPUT;
			runtime.getGuiRuntime().getRecipesGui().show(runtime.getJeiHelpers().getFocusFactory().createFocus(role, VanillaTypes.ITEM_STACK, stack));
			return true;
		};
	}

	@Override
	public void onRuntimeUnavailable() {
		RecipeViewerHooks.showCategory = id -> false;
		RecipeViewerHooks.showItem = (stack, uses) -> false;
	}
}

package dev.hemicraft.client.compat.rei;

import dev.architectury.event.CompoundEventResult;
import net.minecraft.network.chat.Component;
import dev.hemicraft.client.compat.TerminalRecipes;
import dev.hemicraft.client.screen.TerminalScreen;
import dev.hemicraft.logistics.terminal.TerminalContent;
import dev.hemicraft.logistics.terminal.TerminalMenu;
import me.shedaniel.rei.api.common.entry.InputIngredient;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import java.util.Collections;
import java.util.ArrayList;
import dev.hemicraft.processing.plant.PlantContent;
import dev.hemicraft.redstone.RedstoneContent;
import me.shedaniel.rei.api.client.gui.drag.DraggingContext;
import me.shedaniel.rei.api.client.gui.drag.DraggedAcceptorResult;
import me.shedaniel.rei.api.client.gui.drag.DraggableStackVisitor;
import me.shedaniel.rei.api.client.gui.drag.DraggableStack;
import me.shedaniel.rei.api.client.registry.transfer.simple.SimpleTransferHandler;
import me.shedaniel.rei.api.client.registry.transfer.TransferHandlerRegistry;
import me.shedaniel.rei.api.client.registry.transfer.TransferHandler;
import me.shedaniel.rei.api.client.registry.screen.ScreenRegistry;
import me.shedaniel.rei.api.common.display.Display;
import net.minecraft.client.gui.screens.Screen;
import java.util.stream.Stream;
import net.minecraft.world.item.ItemStack;
import java.util.stream.IntStream;
import dev.hemicraft.redstone.bench.ProjectBenchMenu;
import dev.hemicraft.machine.MachineMenu;
import dev.hemicraft.logistics.crafting.AutoCrafterBlockEntity;
import dev.hemicraft.logistics.LogisticsContent;
import dev.hemicraft.client.screen.FilterScreen;
import dev.hemicraft.client.compat.ExtraRecipeViews;
import dev.hemicraft.client.compat.MachineRecipeViews;
import dev.hemicraft.client.compat.RecipeViewerHooks;
import dev.hemicraft.compat.rei.MachineDisplay;
import dev.hemicraft.machine.recipe.MachineRecipeKind;
import dev.hemicraft.processing.ProcessingContent;
import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.client.registry.category.CategoryRegistry;
import me.shedaniel.rei.api.client.registry.display.DisplayRegistry;
import me.shedaniel.rei.api.client.view.ViewSearchBuilder;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.util.EntryStacks;
import dev.hemicraft.client.screen.MachineScreen;
import java.util.List;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.registry.screen.ExclusionZones;
import net.minecraft.client.renderer.Rect2i;

/** REI client plugin: machine recipe categories and other processes, the machines as workstations, electric furnaces for smelting. */
public final class HCReiClientPlugin implements REIClientPlugin {
	/** REI's built-in smelting category, referenced by id so the default plugin is not needed at compile time. */
	private static final CategoryIdentifier<Display> CRAFTING = CategoryIdentifier.of("minecraft", "plugins/crafting");
	private static final CategoryIdentifier<?> SMELTING = CategoryIdentifier.of("minecraft", "plugins/smelting");

	@Override
	public void registerCategories(CategoryRegistry registry) {
		for (MachineRecipeKind kind : MachineRecipeKind.values()) {
			registry.add(new MachineCategory(kind));
			registry.addWorkstations(MachineDisplay.CATEGORIES.get(kind), EntryStacks.of(MachineRecipeViews.machine(kind)), EntryStacks.of(PlantContent.PLANT.block()));
		}
		registry.addWorkstations(CRAFTING, EntryStacks.of(RedstoneContent.PROJECT_BENCH), EntryStacks.of(LogisticsContent.AUTO_CRAFTER.block()),
			EntryStacks.of(TerminalContent.TERMINAL));
		registry.addWorkstations(SMELTING, EntryStacks.of(ProcessingContent.ELECTRIC_FURNACE.block()),
			EntryStacks.of(ProcessingContent.INDUCTION_FURNACE.block()), EntryStacks.of(PlantContent.PLANT.block()));
		for (ExtraRecipeViews.Category category : ExtraRecipeViews.Category.values()) {
			registry.add(new ExtraCategory(category));
			registry.addWorkstations(ExtraDisplay.category(category), EntryStacks.of(category.machine()));
		}
		registry.addWorkstations(ExtraDisplay.category(ExtraRecipeViews.Category.RECYCLING), EntryStacks.of(PlantContent.PLANT.block()));
	}

	@Override
	public void registerExclusionZones(ExclusionZones zones) {
		zones.register(MachineScreen.class, (MachineScreen screen) -> {
			Rect2i area = screen.sidesArea();
			return area == null ? List.of() : List.of(rectangle(area));
		});
	}

	/** The plus button lays a recipe out in the project bench or the auto crafter. */
	@Override
	public void registerTransferHandlers(TransferHandlerRegistry registry) {
		registry.register(SimpleTransferHandler.create(ProjectBenchMenu.class, CRAFTING, new SimpleTransferHandler.IntRange(0, 9)));
		TransferHandler crafter = SimpleTransferHandler.create(MachineMenu.class, CRAFTING, new SimpleTransferHandler.IntRange(0, AutoCrafterBlockEntity.GRID));
		registry.register(new TransferHandler() {
			@Override
			public ApplicabilityResult checkApplicable(Context context) {
				return context.getMenu() instanceof MachineMenu menu && menu.layout() == LogisticsContent.AUTO_CRAFTER_LAYOUT ? crafter.checkApplicable(context)
					: ApplicabilityResult.createNotApplicable();
			}

			@Override
			public Result handle(Context context) {
				return crafter.handle(context);
			}
		});
		registry.register(new TransferHandler() {
			@Override
			public ApplicabilityResult checkApplicable(Context context) {
				return context.getMenu() instanceof TerminalMenu && context.getDisplay().getCategoryIdentifier().equals(CRAFTING) ? ApplicabilityResult.createApplicable()
					: ApplicabilityResult.createNotApplicable();
			}

			@Override
			public Result handle(Context context) {
				TerminalMenu menu = (TerminalMenu) context.getMenu();
				List<List<ItemStack>> cells = new ArrayList<>(Collections.nCopies(TerminalMenu.GRID, List.of()));
				List<EntryIngredient> inputs = new ArrayList<>(Collections.nCopies(TerminalMenu.GRID, EntryIngredient.empty()));
				for (InputIngredient<EntryStack<?>> input : context.getDisplay().getInputIngredients(menu, context.getMinecraft().player)) {
					if (input.getIndex() < TerminalMenu.GRID) {
						cells.set(input.getIndex(), input.get().stream().map(EntryStack::getValue).filter(ItemStack.class::isInstance).map(ItemStack.class::cast).toList());
						inputs.set(input.getIndex(), EntryIngredient.of(input.get()));
					}
				}
				TerminalRecipes.Layout layout = TerminalRecipes.choose(menu, cells);
				if (!layout.missing().isEmpty()) {
					return Result.createFailed(Component.translatable(TerminalRecipes.MISSING)).tooltipMissing(layout.missing().stream().map(inputs::get).toList());
				}
				if (context.isActuallyCrafting()) {
					layout.send(menu);
				}
				return Result.createSuccessful().blocksFurtherHandling();
			}
		});
	}

	@Override
	public void registerScreens(ScreenRegistry registry) {
		registry.registerFocusedStack((screen, mouse) -> screen instanceof TerminalScreen terminal && terminal.entry(mouse.x, mouse.y) != null
			? CompoundEventResult.interruptTrue(EntryStacks.of(terminal.entry(mouse.x, mouse.y).stack())) : CompoundEventResult.pass());
		registry.registerDraggableStackVisitor(new DraggableStackVisitor<FilterScreen>() {
			@Override
			public <R extends Screen> boolean isHandingScreen(R screen) {
				return screen instanceof FilterScreen;
			}

			@Override
			public Stream<BoundsProvider> getDraggableAcceptingBounds(DraggingContext<FilterScreen> context, DraggableStack stack) {
				return IntStream.range(0, context.getScreen().getMenu().size()).mapToObj(slot -> BoundsProvider.ofRectangle(rectangle(context.getScreen().area(slot))));
			}

			@Override
			public DraggedAcceptorResult acceptDraggedStack(DraggingContext<FilterScreen> context, DraggableStack stack) {
				FilterScreen screen = context.getScreen();
				for (int slot = 0; slot < screen.getMenu().size() && stack.getStack().getValue() instanceof ItemStack item; slot++) {
					if (rectangle(screen.area(slot)).contains(context.getCurrentPosition())) {
						screen.set(slot, item);
						return DraggedAcceptorResult.ACCEPTED;
					}
				}
				return DraggedAcceptorResult.PASS;
			}
		});
	}

	private static Rectangle rectangle(Rect2i area) {
		return new Rectangle(area.getX(), area.getY(), area.getWidth(), area.getHeight());
	}

	@Override
	public void registerDisplays(DisplayRegistry registry) {
		RecipeViewerHooks.showCategory = id -> ViewSearchBuilder.builder().addCategory(CategoryIdentifier.of(id)).open();
		RecipeViewerHooks.showItem = (stack, uses) -> {
			EntryStack<?> entry = EntryStacks.of(stack);
			ViewSearchBuilder search = ViewSearchBuilder.builder();
			return (uses ? search.addUsagesFor(entry) : search.addRecipesFor(entry)).open();
		};
		for (ExtraRecipeViews.Category category : ExtraRecipeViews.Category.values()) {
			ExtraRecipeViews.views(category).forEach(view -> registry.add(new ExtraDisplay(view)));
		}
	}
}

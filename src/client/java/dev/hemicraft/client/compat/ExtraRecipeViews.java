package dev.hemicraft.client.compat;

import dev.hemicraft.HeMiCraft;
import dev.hemicraft.energy.EnergyContent;
import dev.hemicraft.energy.generator.GeothermalGeneratorBlockEntity;
import dev.hemicraft.logistics.LogisticsContent;
import dev.hemicraft.logistics.engine.CombustionFuels;
import dev.hemicraft.logistics.oil.OilContent;
import dev.hemicraft.logistics.oil.RefineryBlockEntity;
import dev.hemicraft.logistics.pipe.FacadeItem;
import dev.hemicraft.logistics.pipe.PipeType;
import dev.hemicraft.machine.MachineText;
import dev.hemicraft.materials.Materials;
import dev.hemicraft.matter.MassFabricatorBlockEntity;
import dev.hemicraft.matter.MatterContent;
import dev.hemicraft.processing.CanningMachineBlockEntity;
import dev.hemicraft.processing.ProcessingContent;
import dev.hemicraft.processing.RecyclerBlockEntity;
import dev.hemicraft.tools.ToolsContent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import org.jspecify.annotations.Nullable;

/**
 * Recipe-viewer-neutral views of the mod's processes that are not data recipes (ADR-0035): canning, recycling,
 * refining, fuels, the mass fabricator, facade crafting and information pages for items found in the world.
 */
public final class ExtraRecipeViews {
	/** One ingredient slot: items, or a fluid amount in droplets. */
	public record Slot(List<ItemStack> items, @Nullable Fluid fluid, long droplets, @Nullable Component tooltip) {
		static Slot of(ItemStack... stacks) {
			return new Slot(List.of(stacks), null, 0, null);
		}

		static Slot of(List<ItemStack> stacks, @Nullable Component tooltip) {
			return new Slot(List.copyOf(stacks), null, 0, tooltip);
		}

		static Slot fluid(Fluid fluid, long droplets) {
			return new Slot(List.of(), fluid, droplets, null);
		}
	}

	/** One displayed process: inputs on the left, outputs on the right, one line of text below. */
	public record View(Category category, List<Slot> inputs, List<Slot> outputs, Component note) {
	}

	public enum Category {
		CANNING,
		RECYCLING,
		REFINING,
		COMBUSTION,
		GEOTHERMAL,
		MASS_FABRICATION;

		public String id() {
			return name().toLowerCase(Locale.ROOT);
		}

		public Component title() {
			return Component.translatable(MachineText.categoryKey(id()));
		}

		/** The machine that runs the process (icon and catalyst). */
		public ItemLike machine() {
			return switch (this) {
				case CANNING -> ProcessingContent.CANNING_MACHINE.block();
				case RECYCLING -> ProcessingContent.RECYCLER.block();
				case REFINING -> LogisticsContent.REFINERY.block();
				case COMBUSTION -> LogisticsContent.COMBUSTION_ENGINE.block();
				case GEOTHERMAL -> EnergyContent.GEOTHERMAL_GENERATOR.block();
				case MASS_FABRICATION -> MatterContent.MASS_FABRICATOR.block();
			};
		}
	}

	public static final String FUEL_NOTE = "gui.hemicraft.recipe_fuel";
	public static final String RECYCLING_NOTE = "gui.hemicraft.recipe_recycling";
	public static final String MATTER_NOTE = "gui.hemicraft.recipe_matter";
	public static final String AMPLIFIER_TOOLTIP = "gui.hemicraft.recipe_amplifier";
	public static final String INFO = "info.hemicraft.";

	/** Junk shown as examples of recycler input; any item works. */
	private static final List<Item> RECYCLING_EXAMPLES = List.of(Items.COBBLESTONE, Items.DIRT, Items.GRAVEL, Items.SAND, Items.NETHERRACK,
		Items.ROTTEN_FLESH, Items.POISONOUS_POTATO, Items.DEEPSLATE, Items.TUFF, Items.ANDESITE, Items.DIORITE, Items.GRANITE);

	private ExtraRecipeViews() {
	}

	public static List<View> views(Category category) {
		List<View> views = new ArrayList<>();
		switch (category) {
			case CANNING -> {
				for (Item item : BuiltInRegistries.ITEM) {
					ItemStack food = new ItemStack(item);
					int cans = CanningMachineBlockEntity.cans(food);
					if (cans > 0) {
						views.add(new View(category, List.of(Slot.of(food), Slot.of(new ItemStack(ProcessingContent.TIN_CAN, cans))),
							List.of(Slot.of(new ItemStack(ProcessingContent.FILLED_TIN_CAN, cans))),
							energy(CanningMachineBlockEntity.TIME, CanningMachineBlockEntity.EU_PER_TICK)));
					}
				}
			}
			case RECYCLING -> views.add(new View(category,
				List.of(Slot.of(RECYCLING_EXAMPLES.stream().map(ItemStack::new).toList(), null)),
				List.of(Slot.of(List.of(new ItemStack(ProcessingContent.SCRAP)), MachineRecipeViews.chance(RecyclerBlockEntity.SCRAP_CHANCE))),
				Component.translatable(RECYCLING_NOTE, Math.round(RecyclerBlockEntity.SCRAP_CHANCE * 100))));
			case REFINING -> views.add(new View(category, List.of(Slot.fluid(OilContent.OIL.source(), FluidConstants.BUCKET)),
				List.of(Slot.fluid(OilContent.FUEL.source(), FluidConstants.BUCKET)),
				energy((int) (FluidConstants.BUCKET / RefineryBlockEntity.DROPLETS_PER_TICK), RefineryBlockEntity.EU_PER_TICK)));
			case COMBUSTION -> {
				for (Map.Entry<Fluid, CombustionFuels.Fuel> entry : CombustionFuels.all().entrySet()) {
					CombustionFuels.Fuel fuel = entry.getValue();
					views.add(new View(category, List.of(Slot.fluid(entry.getKey(), FluidConstants.BUCKET)), List.of(),
						fuel(fuel.milliEuPerTick() / 1000.0, fuel.ticksPerBucket())));
				}
				views.sort((a, b) -> a.note().getString().compareTo(b.note().getString()));
			}
			case GEOTHERMAL -> views.add(new View(category, List.of(Slot.fluid(Fluids.LAVA, FluidConstants.BUCKET)), List.of(),
				fuel(GeothermalGeneratorBlockEntity.EU_PER_TICK,
					(int) (GeothermalGeneratorBlockEntity.EU_PER_BUCKET / GeothermalGeneratorBlockEntity.EU_PER_TICK))));
			case MASS_FABRICATION -> views.add(new View(category,
				List.of(Slot.of(List.of(new ItemStack(ProcessingContent.SCRAP), new ItemStack(ProcessingContent.SCRAP_BOX)),
					Component.translatable(AMPLIFIER_TOOLTIP, MassFabricatorBlockEntity.SCRAP_AMPLIFIER, MassFabricatorBlockEntity.SCRAP_BOX_AMPLIFIER))),
				List.of(Slot.of(new ItemStack(MatterContent.UU_MATTER))),
				Component.translatable(MATTER_NOTE, String.format(Locale.ROOT, "%,d", MassFabricatorBlockEntity.COST).replace(',', ' '))));
		}
		return views;
	}

	/** Facade crafting as plain shapeless recipes, one per facade-capable block, so viewers can show and search them. */
	public static List<RecipeHolder<CraftingRecipe>> facadeRecipes() {
		Ingredient pipe = Ingredient.of(LogisticsContent.ITEM_PIPES.get(PipeType.COBBLESTONE).asItem());
		List<RecipeHolder<CraftingRecipe>> recipes = new ArrayList<>();
		for (Item item : BuiltInRegistries.ITEM) {
			if (item instanceof BlockItem blockItem && FacadeItem.valid(blockItem.getBlock())) {
				ItemStack result = FacadeItem.of(blockItem.getBlock(), FacadeItem.PER_CRAFT);
				ShapelessRecipe recipe = new ShapelessRecipe(new Recipe.CommonInfo(false),
					new CraftingRecipe.CraftingBookInfo(CraftingBookCategory.BUILDING, "facade"), ItemStackTemplate.fromNonEmptyStack(result),
					List.of(Ingredient.of(item), pipe));
				var key = BuiltInRegistries.ITEM.getKey(item);
				recipes.add(new RecipeHolder<>(ResourceKey.create(Registries.RECIPE,
					HeMiCraft.id("facade/" + key.getNamespace() + "/" + key.getPath())), recipe));
			}
		}
		return recipes;
	}

	/** Items that do not come from a recipe, with the translation key of the page that explains where to get them. */
	public static Map<ItemLike, String> infoPages() {
		return Map.ofEntries(
			Map.entry(Materials.RESIN, INFO + "sticky_resin"),
			Map.entry(Materials.RUBBER_SAPLING, INFO + "rubber_sapling"),
			Map.entry(OilContent.OIL.bucket(), INFO + "oil"),
			Map.entry(Materials.MARBLE, INFO + "marble"),
			Map.entry(ProcessingContent.SCRAP, INFO + "scrap"),
			Map.entry(ProcessingContent.SCRAP_BOX, INFO + "scrap_box"),
			Map.entry(MatterContent.UU_MATTER, INFO + "uu_matter"),
			Map.entry(ProcessingContent.IRIDIUM_ORE, INFO + "iridium_ore"),
			Map.entry(ProcessingContent.FILLED_TIN_CAN, INFO + "filled_tin_can"),
			Map.entry(LogisticsContent.FACADE, INFO + "facade"),
			Map.entry(LogisticsContent.PAINTBRUSH, INFO + "paintbrush"),
			Map.entry(ToolsContent.ELECTRIC_TREETAP, INFO + "sticky_resin"));
	}

	private static Component energy(int ticks, long euPerTick) {
		return Component.translatable(MachineText.RECIPE_ENERGY, ticks * euPerTick, ticks / 20);
	}

	private static Component fuel(double euPerTick, int ticks) {
		String rate = euPerTick == Math.rint(euPerTick) ? Long.toString((long) euPerTick) : String.format(Locale.ROOT, "%.1f", euPerTick);
		return Component.translatable(FUEL_NOTE, rate, ticks / 20, Math.round(euPerTick * ticks));
	}
}

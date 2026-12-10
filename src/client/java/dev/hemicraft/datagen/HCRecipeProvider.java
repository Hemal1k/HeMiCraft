package dev.hemicraft.datagen;

import dev.hemicraft.logistics.terminal.TerminalContent;
import dev.hemicraft.processing.plant.PlantContent;
import dev.hemicraft.backpack.BackpackContent;
import dev.hemicraft.backpack.BackpackModule;
import dev.hemicraft.backpack.BackpackTier;
import net.minecraft.data.recipes.SmithingTransformRecipeBuilder;
import dev.hemicraft.HeMiCraft;
import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.core.item.CoreItems;
import dev.hemicraft.energy.EnergyContent;
import dev.hemicraft.energy.cable.CableType;
import dev.hemicraft.energy.storage.StorageTier;
import dev.hemicraft.logistics.LogisticsContent;
import dev.hemicraft.logistics.pipe.PipeType;
import dev.hemicraft.machine.UpgradeItem;
import dev.hemicraft.machine.recipe.MachineRecipe;
import dev.hemicraft.machine.recipe.MachineRecipeKind;
import dev.hemicraft.nuclear.NuclearContent;
import dev.hemicraft.processing.ProcessingContent;
import dev.hemicraft.worldgen.RuinContent;
import dev.hemicraft.materials.GemSet;
import dev.hemicraft.materials.Materials;
import dev.hemicraft.materials.RubberWood;
import dev.hemicraft.materials.MetalSet;
import dev.hemicraft.materials.HCTags;
import dev.hemicraft.tools.ToolsContent;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricRecipeProvider;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalItemTags;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.recipes.RecipeBuilder;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.SimpleCookingRecipeBuilder;
import net.minecraft.data.recipes.SingleItemRecipeBuilder;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.ItemLike;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;

/** Crafting, smelting and stonecutting recipes of the core and materials module. Ingredients use {@code c:} tags. */
public final class HCRecipeProvider extends FabricRecipeProvider {
	public HCRecipeProvider(FabricPackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
		super(output, registries);
	}

	@Override
	public String getName() {
		return "HeMiCraft recipes";
	}

	@Override
	protected RecipeProvider createRecipeProvider(HolderLookup.Provider registries, BootstrapContext<Recipe<?>> recipes,
			BootstrapContext<Advancement> advancements) {
		return new Recipes(recipes, advancements);
	}

	private static final class Recipes extends RecipeProvider {
		private static final int SMELT_TIME = 200;
		private static final int BLAST_TIME = 100;

		Recipes(BootstrapContext<Recipe<?>> recipes, BootstrapContext<Advancement> advancements) {
			super(recipes, advancements);
		}

		private void backpackUpgrade(BackpackTier from, BackpackTier to, Item template, Item addition) {
			SmithingTransformRecipeBuilder.smithing(Ingredient.of(template), Ingredient.of(BackpackContent.BACKPACKS.get(from)), Ingredient.of(addition),
				RecipeCategory.TOOLS, BackpackContent.BACKPACKS.get(to)).unlocks("has_backpack", has(BackpackContent.BACKPACKS.get(from)))
				.save(output, id(to.id));
		}

		private static ResourceKey<Recipe<?>> id(String path) {
			return ResourceKey.create(Registries.RECIPE, HeMiCraft.id(path));
		}

		private static String name(ItemLike item) {
			return getItemName(item);
		}

		@Override
		public void buildRecipes() {
			metals();
			gems();
			alloysAndSilicon();
			gears();
			rubber();
			marble();
			basalt();
			tools();
			energy();
			logistics();
			machines();
		}

		private void metals() {
			for (MetalSet set : MetalSet.all()) {
				Item ingot = set.vanilla ? vanillaIngot(set.id) : set.ingot;
				if (set.raw != null && ingot != null) {
					smeltAndBlast(set.raw, ingot, 0.7F);
				}
				if (set.ore != null && ingot != null) {
					smeltAndBlast(set.ore, ingot, 0.7F);
					smeltAndBlast(set.deepslateOre, ingot, 0.7F);
				}
				if (set.dust != null && ingot != null) {
					smeltAndBlast(set.dust, ingot, 0.1F);
				}
				if (set.ingot != null && set.nugget != null) {
					nineBlockStorageRecipes(RecipeCategory.MISC, set.nugget, RecipeCategory.MISC, set.ingot,
						HeMiCraft.MOD_ID + ":" + name(set.ingot) + "_from_nuggets", null,
						HeMiCraft.MOD_ID + ":" + name(set.nugget), null);
				}
				if (set.ingot != null && set.storageBlock != null) {
					nineBlockStorageRecipes(RecipeCategory.MISC, set.ingot, RecipeCategory.BUILDING_BLOCKS, set.storageBlock,
						HeMiCraft.MOD_ID + ":" + name(set.storageBlock), null,
						HeMiCraft.MOD_ID + ":" + name(set.ingot) + "_from_block", null);
				}
				if (set.raw != null && set.rawBlock != null) {
					nineBlockStorageRecipes(RecipeCategory.MISC, set.raw, RecipeCategory.BUILDING_BLOCKS, set.rawBlock,
						HeMiCraft.MOD_ID + ":" + name(set.rawBlock), null,
						HeMiCraft.MOD_ID + ":" + name(set.raw) + "_from_block", null);
				}
				if (set.plate != null) {
					// IC2-style manual plate: forge hammer + ingot (hammer takes damage, see ForgeHammerItem)
					shapeless(RecipeCategory.MISC, set.plate)
						.requires(Materials.FORGE_HAMMER)
						.requires(HCTags.ingots(set.id))
						.unlockedBy("has_ingot", has(HCTags.ingots(set.id)))
						.save(output, id(name(set.plate)));
				}
			}
			// Bronze dust: 3 copper + 1 tin (IC2 ratio)
			shapeless(RecipeCategory.MISC, Materials.BRONZE.dust, 4)
				.requires(tag(HCTags.dusts("copper")), 3)
				.requires(HCTags.dusts("tin"))
				.unlockedBy("has_tin_dust", has(HCTags.dusts("tin")))
				.save(output, id("bronze_dust"));
			// Refined iron: smelt iron (IC2 classic route; the blast furnace route comes with Phase 4 machines)
			smeltAndBlast(Items.IRON_INGOT, Materials.REFINED_IRON.ingot, 0.2F);
		}

		private static Item vanillaIngot(String id) {
			return switch (id) {
				case "copper" -> Items.COPPER_INGOT;
				case "iron" -> Items.IRON_INGOT;
				case "gold" -> Items.GOLD_INGOT;
				default -> throw new IllegalArgumentException(id);
			};
		}

		private void gems() {
			for (GemSet set : GemSet.all()) {
				nineBlockStorageRecipes(RecipeCategory.MISC, set.gem, RecipeCategory.BUILDING_BLOCKS, set.storageBlock,
					HeMiCraft.MOD_ID + ":" + name(set.storageBlock), null, HeMiCraft.MOD_ID + ":" + name(set.gem) + "_from_block", null);
				smeltAndBlast(set.ore, set.gem, 1.0F);
				smeltAndBlast(set.deepslateOre, set.gem, 1.0F);
			}
		}

		private void alloysAndSilicon() {
			nineBlockStorageRecipes(RecipeCategory.MISC, Materials.ELECTROTINE_DUST, RecipeCategory.BUILDING_BLOCKS, Materials.ELECTROTINE_BLOCK,
				HeMiCraft.MOD_ID + ":electrotine_block", null, HeMiCraft.MOD_ID + ":electrotine_dust_from_block", null);
			smeltAndBlast(Materials.ELECTROTINE_ORE, Materials.ELECTROTINE_DUST, 0.7F);
			smeltAndBlast(Materials.DEEPSLATE_ELECTROTINE_ORE, Materials.ELECTROTINE_DUST, 0.7F);
			for (dev.hemicraft.materials.BasaltOres.Ore ore : dev.hemicraft.materials.BasaltOres.all()) {
				smeltAndBlast(ore.block(), ore.drop() == net.minecraft.world.item.Items.RAW_GOLD ? net.minecraft.world.item.Items.GOLD_INGOT : ore.drop(),
					ore.electrotine() ? 0.7F : 1.0F);
			}

			compound(Materials.RED_ALLOY_COMPOUND, ConventionalItemTags.COPPER_INGOTS, ConventionalItemTags.REDSTONE_DUSTS, 4);
			smeltAndBlast(Materials.RED_ALLOY_COMPOUND, Materials.RED_ALLOY_INGOT, 0.3F);
			compound(Materials.ELECTROTINE_ALLOY_COMPOUND, ConventionalItemTags.IRON_INGOTS, HCTags.dusts("electrotine"), 4);
			smeltAndBlast(Materials.ELECTROTINE_ALLOY_COMPOUND, Materials.ELECTROTINE_INGOT, 0.3F);

			// Sand coal compound: 8 sand around a coal block (Project Red)
			shaped(RecipeCategory.MISC, Materials.SILICON_COMPOUND)
				.define('S', ItemTags.SAND).define('C', Items.COAL_BLOCK)
				.pattern("SSS").pattern("SCS").pattern("SSS")
				.unlockedBy("has_coal_block", has(Items.COAL_BLOCK))
				.save(output, id("silicon_compound"));
			smeltAndBlast(Materials.SILICON_COMPOUND, Materials.SILICON_BOULE, 0.5F);
			shapeless(RecipeCategory.MISC, Materials.SILICON, 8)
				.requires(Materials.FORGE_HAMMER).requires(Materials.SILICON_BOULE)
				.unlockedBy("has_boule", has(Materials.SILICON_BOULE))
				.save(output, id("silicon"));
			compound(Materials.INFUSED_SILICON_COMPOUND, HCTags.SILICON, ConventionalItemTags.REDSTONE_DUSTS, 8);
			smeltAndBlast(Materials.INFUSED_SILICON_COMPOUND, Materials.INFUSED_SILICON, 0.3F);
			compound(Materials.ENERGIZED_SILICON_COMPOUND, HCTags.SILICON, ConventionalItemTags.GLOWSTONE_DUSTS, 8);
			smeltAndBlast(Materials.ENERGIZED_SILICON_COMPOUND, Materials.ENERGIZED_SILICON, 0.3F);
		}

		/** Shapeless compound: one core item plus {@code count} additives. */
		private void compound(Item result, TagKey<Item> core, TagKey<Item> additive, int count) {
			shapeless(RecipeCategory.MISC, result)
				.requires(core)
				.requires(tag(additive), count)
				.unlockedBy("has_core", has(core))
				.save(output, id(name(result)));
		}

		private void gears() {
			// BuildCraft gear ladder: each tier wraps the previous gear in four units of material
			shaped(RecipeCategory.MISC, Materials.WOODEN_GEAR)
				.define('S', Items.STICK)
				.pattern(" S ").pattern("S S").pattern(" S ")
				.unlockedBy("has_stick", has(Items.STICK))
				.save(output, id("wooden_gear"));
			gear(Materials.STONE_GEAR, tag(ItemTags.STONE_CRAFTING_MATERIALS), Materials.WOODEN_GEAR);
			gear(Materials.IRON.gear, tag(ConventionalItemTags.IRON_INGOTS), Materials.STONE_GEAR);
			gear(Materials.TIN.gear, tag(HCTags.ingots("tin")), Materials.STONE_GEAR);
			gear(Materials.BRONZE.gear, tag(HCTags.ingots("bronze")), Materials.STONE_GEAR);
			gear(Materials.GOLD.gear, tag(ConventionalItemTags.GOLD_INGOTS), Materials.IRON.gear);
			gear(Materials.DIAMOND_GEAR, tag(ConventionalItemTags.DIAMOND_GEMS), Materials.GOLD.gear);
		}

		private void gear(Item result, Ingredient material, Item previous) {
			shaped(RecipeCategory.MISC, result)
				.define('M', material).define('G', previous)
				.pattern(" M ").pattern("MGM").pattern(" M ")
				.unlockedBy("has_previous_gear", has(previous))
				.save(output, id(name(result)));
		}

		private void rubber() {
			planksFromLogs(Materials.RUBBER_PLANKS, HCTags.RUBBER_LOGS, 4);
			woodFromLogs(Materials.RUBBER_WOOD, Materials.RUBBER_LOG);
			finish(stairBuilder(Materials.RUBBER_STAIRS, Ingredient.of(Materials.RUBBER_PLANKS)), Materials.RUBBER_PLANKS, "rubber_stairs");
			finish(slabBuilder(RecipeCategory.BUILDING_BLOCKS, Materials.RUBBER_SLAB, Ingredient.of(Materials.RUBBER_PLANKS)),
				Materials.RUBBER_PLANKS, "rubber_slab");
			Ingredient planks = Ingredient.of(Materials.RUBBER_PLANKS);
			woodFromLogs(RubberWood.STRIPPED_WOOD, RubberWood.STRIPPED_LOG);
			finish(fenceBuilder(RubberWood.FENCE, planks), Materials.RUBBER_PLANKS, "rubber_fence");
			finish(fenceGateBuilder(RubberWood.FENCE_GATE, planks), Materials.RUBBER_PLANKS, "rubber_fence_gate");
			finish(doorBuilder(RubberWood.DOOR, planks), Materials.RUBBER_PLANKS, "rubber_door");
			finish(trapdoorBuilder(RubberWood.TRAPDOOR, planks), Materials.RUBBER_PLANKS, "rubber_trapdoor");
			finish(buttonBuilder(RubberWood.BUTTON, planks), Materials.RUBBER_PLANKS, "rubber_button");
			finish(pressurePlateBuilder(RecipeCategory.REDSTONE, RubberWood.PRESSURE_PLATE, planks), Materials.RUBBER_PLANKS,
				"rubber_pressure_plate");
			shelf(RubberWood.SHELF, RubberWood.STRIPPED_LOG);
			smeltAndBlast(Materials.RESIN, Materials.RUBBER, 0.1F);
		}

		private void marble() {
			finish(bricksBuilder(RecipeCategory.BUILDING_BLOCKS, Materials.MARBLE_BRICKS, Ingredient.of(Materials.MARBLE)), Materials.MARBLE,
				"marble_bricks");
			family(Materials.MARBLE, Materials.MARBLE_STAIRS, Materials.MARBLE_SLAB, Materials.MARBLE_WALL);
			family(Materials.MARBLE_BRICKS, Materials.MARBLE_BRICK_STAIRS, Materials.MARBLE_BRICK_SLAB, Materials.MARBLE_BRICK_WALL);
			stonecut(Materials.MARBLE_BRICKS, Materials.MARBLE, 1);
			stonecut(Materials.MARBLE_BRICK_STAIRS, Materials.MARBLE, 1);
			stonecut(Materials.MARBLE_BRICK_SLAB, Materials.MARBLE, 2);
			stonecut(Materials.MARBLE_BRICK_WALL, Materials.MARBLE, 1);
		}

		private void basalt() {
			SimpleCookingRecipeBuilder.smelting(Ingredient.of(Materials.BASALT_COBBLE), RecipeCategory.BUILDING_BLOCKS,
				net.minecraft.world.item.crafting.CookingBookCategory.BLOCKS, Materials.BASALT, 0.1F, 200)
				.unlockedBy(getHasName(Materials.BASALT_COBBLE), has(Materials.BASALT_COBBLE)).save(output, id("volcanic_basalt"));
			finish(bricksBuilder(RecipeCategory.BUILDING_BLOCKS, Materials.BASALT_BRICKS, Ingredient.of(Materials.BASALT)), Materials.BASALT,
				"volcanic_basalt_bricks");
			for (Materials.StoneSet set : Materials.blockSets()) {
				family(set.base, set.stairs, set.slab, set.wall);
			}
			stonecut(Materials.BASALT_BRICKS, Materials.BASALT, 1);
			stonecut(Materials.BASALT_BRICK_SET.stairs, Materials.BASALT, 1);
			stonecut(Materials.BASALT_BRICK_SET.slab, Materials.BASALT, 2);
			stonecut(Materials.BASALT_BRICK_SET.wall, Materials.BASALT, 1);
		}

		private void family(ItemLike base, ItemLike stairs, ItemLike slab, ItemLike wall) {
			finish(stairBuilder(stairs, Ingredient.of(base)), base, name(stairs));
			finish(slabBuilder(RecipeCategory.BUILDING_BLOCKS, slab, Ingredient.of(base)), base, name(slab));
			finish(wallBuilder(RecipeCategory.DECORATIONS, wall, Ingredient.of(base)), base, name(wall));
			stonecut(stairs, base, 1);
			stonecut(slab, base, 2);
			stonecut(wall, base, 1);
		}

		private void stonecut(ItemLike result, ItemLike base, int count) {
			SingleItemRecipeBuilder.stonecutting(Ingredient.of(base), RecipeCategory.BUILDING_BLOCKS, result, count)
				.unlockedBy(getHasName(base), has(base))
				.save(output, id(name(result) + "_from_" + name(base) + "_stonecutting"));
		}

		private void finish(RecipeBuilder builder, ItemLike unlock, String path) {
			builder.unlockedBy(getHasName(unlock), has(unlock)).save(output, id(path));
		}

		private void tools() {
			shaped(RecipeCategory.TOOLS, CoreItems.WRENCH)
				.define('B', HCTags.ingots("bronze"))
				.pattern("B B").pattern("BBB").pattern(" B ")
				.unlockedBy("has_bronze", has(HCTags.ingots("bronze")))
				.save(output, id("wrench"));
			shaped(RecipeCategory.TOOLS, Materials.TREETAP)
				.define('P', ItemTags.PLANKS)
				.pattern(" P ").pattern("PPP").pattern("P  ")
				.unlockedBy("has_planks", has(ItemTags.PLANKS))
				.save(output, id("treetap"));
			shaped(RecipeCategory.TOOLS, Materials.FORGE_HAMMER)
				.define('I', ConventionalItemTags.IRON_INGOTS).define('S', Items.STICK)
				.pattern("II ").pattern("ISS").pattern("II ")
				.unlockedBy("has_iron", has(ConventionalItemTags.IRON_INGOTS))
				.save(output, id("forge_hammer"));
		}

		// ------------------------------------------------------------ energy (Phase 4)

		private static ItemLike cable(CableType type) {
			return EnergyContent.CABLES.get(type);
		}

		private void energy() {
			bareCable(CableType.TIN, HCTags.ingots("tin"));
			bareCable(CableType.COPPER, ConventionalItemTags.COPPER_INGOTS);
			bareCable(CableType.GOLD, ConventionalItemTags.GOLD_INGOTS);
			bareCable(CableType.HV, HCTags.ingots("refined_iron"));
			insulate(CableType.COPPER, CableType.INSULATED_COPPER);
			insulate(CableType.GOLD, CableType.INSULATED_GOLD);
			insulate(CableType.HV, CableType.INSULATED_HV);
			shaped(RecipeCategory.REDSTONE, cable(CableType.GLASS_FIBRE), 4)
				.define('G', Items.GLASS).define('R', ConventionalItemTags.REDSTONE_DUSTS).define('D', HCTags.CRYSTAL_GEMS)
				.pattern("GGG").pattern("RDR").pattern("GGG")
				.unlockedBy("has_gem", has(HCTags.CRYSTAL_GEMS))
				.save(output, id("glass_fibre_cable"));
			// silver conducts better: more cable from one gem
			shaped(RecipeCategory.REDSTONE, cable(CableType.GLASS_FIBRE), 6)
				.define('G', Items.GLASS).define('S', HCTags.dusts("silver")).define('D', HCTags.CRYSTAL_GEMS)
				.pattern("GGG").pattern("SDS").pattern("GGG")
				.unlockedBy("has_silver_dust", has(HCTags.dusts("silver")))
				.save(output, id("glass_fibre_cable_from_silver"));

			ItemLike insulatedCopper = cable(CableType.INSULATED_COPPER);
			ItemLike insulatedGold = cable(CableType.INSULATED_GOLD);
			ItemLike insulatedHv = cable(CableType.INSULATED_HV);

			shaped(RecipeCategory.BUILDING_BLOCKS, RuinContent.RUSTY_PLATING, 8)
				.define('P', HCTags.plates("iron")).define('W', Items.WATER_BUCKET)
				.pattern("PPP").pattern("PWP").pattern("PPP")
				.unlockedBy("has_iron_plate", has(HCTags.plates("iron")))
				.save(output, id("rusty_plating"));
			shaped(RecipeCategory.REDSTONE, EnergyContent.RE_BATTERY)
				.define('C', insulatedCopper).define('T', HCTags.plates("tin")).define('R', ConventionalItemTags.REDSTONE_DUSTS)
				.pattern(" C ").pattern("TRT").pattern("TRT")
				.unlockedBy("has_tin_plate", has(HCTags.plates("tin")))
				.save(output, id("re_battery"));
			shaped(RecipeCategory.REDSTONE, EnergyContent.ADVANCED_RE_BATTERY)
				.define('C', insulatedCopper).define('B', HCTags.plates("bronze")).define('D', Materials.COAL_DUST)
				.define('R', ConventionalItemTags.REDSTONE_DUSTS)
				.pattern("CBC").pattern("BDB").pattern("BRB")
				.unlockedBy("has_bronze_plate", has(HCTags.plates("bronze")))
				.save(output, id("advanced_re_battery"));
			shaped(RecipeCategory.REDSTONE, EnergyContent.ENERGY_CRYSTAL)
				.define('R', ConventionalItemTags.REDSTONE_DUSTS).define('D', HCTags.CRYSTAL_GEMS)
				.pattern("RRR").pattern("RDR").pattern("RRR")
				.unlockedBy("has_gem", has(HCTags.CRYSTAL_GEMS))
				.save(output, id("energy_crystal"));
			shaped(RecipeCategory.REDSTONE, EnergyContent.LAPOTRON_CRYSTAL)
				.define('L', Materials.LAPIS_DUST).define('E', ProcessingContent.ADVANCED_CIRCUIT).define('X', EnergyContent.ENERGY_CRYSTAL)
				.pattern("LEL").pattern("LXL").pattern("LEL")
				.unlockedBy("has_energy_crystal", has(EnergyContent.ENERGY_CRYSTAL))
				.save(output, id("lapotron_crystal"));

			ItemLike generator = EnergyContent.GENERATOR.block();
			shaped(RecipeCategory.REDSTONE, generator)
				.define('B', EnergyContent.RE_BATTERY).define('P', HCTags.plates("refined_iron")).define('F', Items.FURNACE)
				.pattern(" B ").pattern("PPP").pattern(" F ")
				.unlockedBy("has_re_battery", has(EnergyContent.RE_BATTERY))
				.save(output, id("generator"));
			shaped(RecipeCategory.REDSTONE, EnergyContent.GEOTHERMAL_GENERATOR.block())
				.define('G', Items.GLASS).define('B', Items.BUCKET).define('P', HCTags.plates("refined_iron")).define('X', generator)
				.pattern("GBG").pattern("GBG").pattern("PXP")
				.unlockedBy("has_generator", has(generator))
				.save(output, id("geothermal_generator"));
			shaped(RecipeCategory.REDSTONE, EnergyContent.SOLAR_PANEL.block())
				.define('G', Items.GLASS).define('S', HCTags.SILICON).define('C', Materials.COAL_DUST).define('W', insulatedCopper)
				.define('X', generator)
				.pattern("GGG").pattern("SCS").pattern("WXW")
				.unlockedBy("has_generator", has(generator))
				.save(output, id("solar_panel"));
			shaped(RecipeCategory.REDSTONE, EnergyContent.SOLAR_PANEL.block(), 2)
				.define('G', Items.GLASS).define('S', HCTags.SILICON).define('C', Materials.COAL_DUST).define('W', HCTags.plates("silver"))
				.define('X', generator)
				.pattern("GGG").pattern("SCS").pattern("WXW")
				.unlockedBy("has_silver_plate", has(HCTags.plates("silver")))
				.save(output, id("solar_panel_from_silver"));
			shaped(RecipeCategory.REDSTONE, EnergyContent.WATER_MILL.block())
				.define('S', Items.STICK).define('P', ItemTags.PLANKS).define('X', generator)
				.pattern("SPS").pattern("PXP").pattern("SPS")
				.unlockedBy("has_generator", has(generator))
				.save(output, id("water_mill"));
			shaped(RecipeCategory.REDSTONE, EnergyContent.WIND_MILL.block())
				.define('P', HCTags.plates("iron")).define('X', generator).define('b', HCTags.gears("bronze"))
				.pattern("PbP").pattern(" X ").pattern("P P")
				.unlockedBy("has_generator", has(generator))
				.save(output, id("wind_mill"));

			ItemLike fieldBackpack = BackpackContent.BACKPACKS.get(BackpackTier.FIELD);
			shaped(RecipeCategory.TOOLS, fieldBackpack)
				.define('L', Items.LEATHER).define('C', ProcessingContent.ELECTRONIC_CIRCUIT).define('H', ConventionalItemTags.WOODEN_CHESTS).define('B', EnergyContent.RE_BATTERY)
				.pattern("LCL").pattern("LHL").pattern("LBL")
				.unlockedBy("has_re_battery", has(EnergyContent.RE_BATTERY)).save(output, id("field_backpack"));
			// in the smithing table, so the contents stay inside
			backpackUpgrade(BackpackTier.FIELD, BackpackTier.ENGINEER, ProcessingContent.ADVANCED_CIRCUIT, ProcessingContent.ADVANCED_ALLOY);
			backpackUpgrade(BackpackTier.ENGINEER, BackpackTier.CARBON, EnergyContent.ENERGY_CRYSTAL, ProcessingContent.CARBON_PLATE);
			Map<BackpackModule, ItemLike> cores = Map.of(BackpackModule.MAGNET, Items.COMPASS, BackpackModule.CHARGING, EnergyContent.RE_BATTERY,
				BackpackModule.COMPACTING, Items.PISTON, BackpackModule.FEEDING, ProcessingContent.TIN_CAN, BackpackModule.SORTING, Items.HOPPER);
			cores.forEach((module, core) -> shaped(RecipeCategory.TOOLS, BackpackContent.MODULES.get(module))
				.define('T', HCTags.plates("tin")).define('C', ProcessingContent.ELECTRONIC_CIRCUIT).define('X', core)
				.pattern("TXT").pattern("TCT")
				.unlockedBy("has_backpack", has(fieldBackpack)).save(output, id(module.id + "_module")));
			ItemLike batbox = EnergyContent.STORAGE.get(StorageTier.BATBOX).block();
			ItemLike mfe = EnergyContent.STORAGE.get(StorageTier.MFE).block();
			shaped(RecipeCategory.REDSTONE, batbox)
				.define('P', ItemTags.PLANKS).define('C', cable(CableType.TIN)).define('B', EnergyContent.RE_BATTERY)
				.pattern("PCP").pattern("BBB").pattern("PPP")
				.unlockedBy("has_re_battery", has(EnergyContent.RE_BATTERY))
				.save(output, id("batbox"));
			shaped(RecipeCategory.REDSTONE, EnergyContent.STORAGE.get(StorageTier.CESU).block())
				.define('P', HCTags.plates("bronze")).define('C', insulatedCopper).define('B', EnergyContent.ADVANCED_RE_BATTERY)
				.pattern("PCP").pattern("BBB").pattern("PPP")
				.unlockedBy("has_advanced_re_battery", has(EnergyContent.ADVANCED_RE_BATTERY))
				.save(output, id("cesu"));
			shaped(RecipeCategory.REDSTONE, mfe)
				.define('C', insulatedGold).define('E', EnergyContent.ENERGY_CRYSTAL).define('X', ProcessingContent.MACHINE_CASING)
				.pattern("CEC").pattern("EXE").pattern("CEC")
				.unlockedBy("has_energy_crystal", has(EnergyContent.ENERGY_CRYSTAL))
				.save(output, id("mfe"));
			shaped(RecipeCategory.REDSTONE, EnergyContent.STORAGE.get(StorageTier.MFSU).block())
				.define('L', EnergyContent.LAPOTRON_CRYSTAL).define('D', ConventionalItemTags.DIAMOND_GEMS).define('M', mfe)
				.pattern("LDL").pattern("LML").pattern("LDL")
				.unlockedBy("has_lapotron_crystal", has(EnergyContent.LAPOTRON_CRYSTAL))
				.save(output, id("mfsu"));

			ItemLike lv = EnergyContent.TRANSFORMERS.get(EnergyTier.LV).block();
			ItemLike mv = EnergyContent.TRANSFORMERS.get(EnergyTier.MV).block();
			ItemLike hv = EnergyContent.TRANSFORMERS.get(EnergyTier.HV).block();
			shaped(RecipeCategory.REDSTONE, lv)
				.define('P', ItemTags.PLANKS).define('C', insulatedCopper).define('I', ConventionalItemTags.COPPER_INGOTS)
				.pattern("PCP").pattern("III").pattern("PCP")
				.unlockedBy("has_insulated_copper_cable", has(insulatedCopper))
				.save(output, id("lv_transformer"));
			transformer(mv, insulatedCopper, lv, tag(HCTags.plates("refined_iron")));
			transformer(hv, insulatedGold, mv, Ingredient.of(EnergyContent.ADVANCED_RE_BATTERY));
			transformer(EnergyContent.TRANSFORMERS.get(EnergyTier.EV).block(), insulatedHv, hv, Ingredient.of(EnergyContent.ENERGY_CRYSTAL));
		}

		// ------------------------------------------------------------ machines (Phase 5)

		private void machines() {
			ItemLike circuit = ProcessingContent.ELECTRONIC_CIRCUIT;
			ItemLike advancedCircuit = ProcessingContent.ADVANCED_CIRCUIT;
			ItemLike casing = ProcessingContent.MACHINE_CASING;
			ItemLike advancedCasing = ProcessingContent.ADVANCED_MACHINE_CASING;
			ItemLike insulatedCopper = cable(CableType.INSULATED_COPPER);

			shaped(RecipeCategory.REDSTONE, circuit)
				.define('C', insulatedCopper).define('R', ConventionalItemTags.REDSTONE_DUSTS).define('I', HCTags.plates("refined_iron"))
				.pattern("CCC").pattern("RIR").pattern("CCC")
				.unlockedBy("has_insulated_copper_cable", has(insulatedCopper))
				.save(output, id("electronic_circuit"));
			shaped(RecipeCategory.REDSTONE, advancedCircuit)
				.define('R', ConventionalItemTags.REDSTONE_DUSTS).define('G', ConventionalItemTags.GLOWSTONE_DUSTS)
				.define('L', ConventionalItemTags.LAPIS_GEMS).define('C', circuit)
				.pattern("RGR").pattern("LCL").pattern("RGR")
				.unlockedBy("has_circuit", has(circuit))
				.save(output, id("advanced_circuit"));
			// electrotine conducts as well as glowstone does: a way around the Nether
			shaped(RecipeCategory.REDSTONE, advancedCircuit)
				.define('R', ConventionalItemTags.REDSTONE_DUSTS).define('E', HCTags.ingots("electrotine_alloy"))
				.define('L', ConventionalItemTags.LAPIS_GEMS).define('C', circuit)
				.pattern("RER").pattern("LCL").pattern("RER")
				.unlockedBy("has_electrotine_alloy", has(HCTags.ingots("electrotine_alloy")))
				.save(output, id("advanced_circuit_from_electrotine"));
			shaped(RecipeCategory.BUILDING_BLOCKS, casing)
				.define('I', HCTags.plates("refined_iron"))
				.pattern("III").pattern("I I").pattern("III")
				.unlockedBy("has_refined_iron_plate", has(HCTags.plates("refined_iron")))
				.save(output, id("machine_casing"));
			// salvage from the ruins (ADR-0067): a derelict machine needs two new plates to be a casing again
			shapeless(RecipeCategory.BUILDING_BLOCKS, casing)
				.requires(dev.hemicraft.worldgen.RuinContent.DERELICT_MACHINE).requires(HCTags.plates("refined_iron")).requires(HCTags.plates("refined_iron"))
				.unlockedBy("has_derelict_machine", has(dev.hemicraft.worldgen.RuinContent.DERELICT_MACHINE))
				.save(output, id("machine_casing_from_derelict_machine"));
			smeltAndBlast(dev.hemicraft.worldgen.RuinContent.DERELICT_MACHINE, Items.IRON_INGOT, 0.1F);
			smeltAndBlast(dev.hemicraft.worldgen.RuinContent.RUSTY_PLATING, Items.IRON_INGOT, 0.1F);
			smeltAndBlast(dev.hemicraft.worldgen.RuinContent.RUSTY_SET.stairs, Items.IRON_INGOT, 0.1F);
			smeltAndBlast(dev.hemicraft.worldgen.RuinContent.RUSTY_SET.wall, Items.IRON_INGOT, 0.1F);
			smeltAndBlast(dev.hemicraft.worldgen.RuinContent.RUSTY_SET.slab, Items.IRON_NUGGET, 0.05F);
			// IC2 advanced machine block: carbon plates above and below, advanced alloy on the sides (ADR-0021).
			shaped(RecipeCategory.BUILDING_BLOCKS, advancedCasing)
				.define('C', ProcessingContent.CARBON_PLATE).define('A', ProcessingContent.ADVANCED_ALLOY).define('M', casing)
				.pattern(" C ").pattern("AMA").pattern(" C ")
				.unlockedBy("has_machine_casing", has(casing))
				.save(output, id("advanced_machine_casing"));
			shapeless(RecipeCategory.MISC, ProcessingContent.SCRAP_BOX)
				.requires(ProcessingContent.SCRAP, 9)
				.unlockedBy("has_scrap", has(ProcessingContent.SCRAP))
				.save(output, id("scrap_box"));

			shaped(RecipeCategory.REDSTONE, ProcessingContent.macerator().block())
				.define('F', Items.FLINT).define('S', Items.COBBLESTONE).define('M', casing).define('C', circuit)
				.pattern("FFF").pattern("SMS").pattern(" C ")
				.unlockedBy("has_machine_casing", has(casing))
				.save(output, id("macerator"));
			shaped(RecipeCategory.REDSTONE, ProcessingContent.extractor().block())
				.define('T', Materials.TREETAP).define('M', casing).define('C', circuit)
				.pattern("TMT").pattern("TCT")
				.unlockedBy("has_machine_casing", has(casing))
				.save(output, id("extractor"));
			shaped(RecipeCategory.REDSTONE, ProcessingContent.compressor().block())
				.define('S', Items.STONE).define('M', casing).define('C', circuit)
				.pattern("S S").pattern("SMS").pattern("SCS")
				.unlockedBy("has_machine_casing", has(casing))
				.save(output, id("compressor"));
			shaped(RecipeCategory.REDSTONE, ProcessingContent.ELECTRIC_FURNACE.block())
				.define('C', circuit).define('R', ConventionalItemTags.REDSTONE_DUSTS).define('F', Items.FURNACE)
				.pattern(" C ").pattern("RFR")
				.unlockedBy("has_circuit", has(circuit))
				.save(output, id("electric_furnace"));
			shaped(RecipeCategory.REDSTONE, ProcessingContent.RECYCLER.block())
				.define('G', ConventionalItemTags.GLOWSTONE_DUSTS).define('D', Items.DIRT).define('C', ProcessingContent.compressor().block())
				.define('P', HCTags.plates("refined_iron"))
				.pattern(" G ").pattern("DCD").pattern("PDP")
				.unlockedBy("has_compressor", has(ProcessingContent.compressor().block()))
				.save(output, id("recycler"));
			shaped(RecipeCategory.REDSTONE, ProcessingContent.CANNING_MACHINE.block())
				.define('T', HCTags.plates("tin")).define('C', circuit).define('M', casing)
				.pattern("TCT").pattern("TMT").pattern("TTT")
				.unlockedBy("has_machine_casing", has(casing))
				.save(output, id("canning_machine"));
			shaped(RecipeCategory.REDSTONE, ProcessingContent.ORE_WASHING_PLANT.block())
				.define('P', HCTags.plates("refined_iron")).define('B', Items.BUCKET).define('M', casing).define('C', circuit)
				.pattern("PPP").pattern("BMB").pattern("PCP")
				.unlockedBy("has_machine_casing", has(casing))
				.save(output, id("ore_washing_plant"));
			shaped(RecipeCategory.REDSTONE, ProcessingContent.THERMAL_CENTRIFUGE.block())
				.define('P', HCTags.plates("refined_iron")).define('C', ProcessingContent.ADVANCED_CIRCUIT)
				.define('M', ProcessingContent.ADVANCED_MACHINE_CASING).define('F', ProcessingContent.ELECTRIC_FURNACE.block())
				.pattern(" C ").pattern("PMP").pattern("PFP")
				.unlockedBy("has_advanced_machine_casing", has(ProcessingContent.ADVANCED_MACHINE_CASING))
				.save(output, id("thermal_centrifuge"));
			shaped(RecipeCategory.FOOD, ProcessingContent.TIN_CAN, 4)
				.define('T', HCTags.plates("tin"))
				.pattern("T T").pattern(" T ")
				.unlockedBy("has_tin_plate", has(HCTags.plates("tin")))
				.save(output, id("tin_can"));
			shaped(RecipeCategory.REDSTONE, ProcessingContent.INDUCTION_FURNACE.block())
				.define('C', ConventionalItemTags.COPPER_INGOTS).define('F', ProcessingContent.ELECTRIC_FURNACE.block()).define('M', advancedCasing)
				.pattern("CCC").pattern("CFC").pattern("CMC")
				.unlockedBy("has_advanced_machine_casing", has(advancedCasing))
				.save(output, id("induction_furnace"));

			shaped(RecipeCategory.TOOLS, ProcessingContent.SETTINGS_CARD)
				.define('T', HCTags.plates("tin")).define('R', Items.REDSTONE).define('C', circuit)
				.pattern("TRT").pattern("TCT")
				.unlockedBy("has_circuit", has(circuit))
				.save(output, id("settings_card"));
			shaped(RecipeCategory.REDSTONE, ProcessingContent.upgrade(UpgradeItem.Type.OVERCLOCKER))
				.define('I', Items.ICE).define('W', insulatedCopper).define('C', circuit)
				.pattern("III").pattern("WCW")
				.unlockedBy("has_circuit", has(circuit))
				.save(output, id("overclocker_upgrade"));
			shaped(RecipeCategory.REDSTONE, ProcessingContent.upgrade(UpgradeItem.Type.TRANSFORMER))
				.define('G', Items.GLASS).define('W', cable(CableType.INSULATED_GOLD))
				.define('T', EnergyContent.TRANSFORMERS.get(EnergyTier.MV).block()).define('C', circuit)
				.pattern("GGG").pattern("WTW").pattern("GCG")
				.unlockedBy("has_circuit", has(circuit))
				.save(output, id("transformer_upgrade"));
			shaped(RecipeCategory.REDSTONE, ProcessingContent.upgrade(UpgradeItem.Type.ENERGY_STORAGE))
				.define('P', ItemTags.PLANKS).define('W', insulatedCopper).define('B', EnergyContent.RE_BATTERY).define('C', circuit)
				.pattern("PPP").pattern("WBW").pattern("PCP")
				.unlockedBy("has_circuit", has(circuit))
				.save(output, id("energy_storage_upgrade"));
			shaped(RecipeCategory.REDSTONE, ProcessingContent.upgrade(UpgradeItem.Type.EJECTOR))
				.define('P', HCTags.plates("tin")).define('H', Items.HOPPER).define('T', cable(CableType.TIN)).define('C', circuit)
				.pattern("PHP").pattern("TCT")
				.unlockedBy("has_circuit", has(circuit))
				.save(output, id("ejector_upgrade"));
			shaped(RecipeCategory.REDSTONE, ProcessingContent.upgrade(UpgradeItem.Type.PULLING))
				.define('P', HCTags.plates("tin")).define('S', Items.STICKY_PISTON).define('T', cable(CableType.TIN)).define('C', circuit)
				.pattern("PSP").pattern("TCT")
				.unlockedBy("has_circuit", has(circuit))
				.save(output, id("pulling_upgrade"));

			macerating();
			extracting();
			compressing();
			oreProcessing();
		}

		/** The metal found with each one, as in IC2 (ADR-0069). */
		private static final Map<String, String> BY_PRODUCT = Map.of("iron", "copper", "copper", "tin", "tin", "iron", "gold", "silver",
			"silver", "lead", "lead", "silver", "uranium", "lead");

		/**
		 * Ore processing (ADR-0069): the macerator crushes ore into two crushed ores, which smelt to an ingot or grind to a dust.
		 * Washed and spun, each gives a dust, two tiny piles more and a tiny pile of its by-product.
		 */
		private void oreProcessing() {
			Map<String, MetalSet> sets = new HashMap<>();
			MetalSet.all().forEach(set -> sets.put(set.id, set));
			for (MetalSet set : MetalSet.all()) {
				if (set.crushed == null) {
					continue;
				}
				Item ingot = set.vanilla ? vanillaIngot(set.id) : set.ingot;
				MetalSet by = sets.get(BY_PRODUCT.getOrDefault(set.id, set.id));
				machine(MachineRecipeKind.MACERATING, "crushed_" + set.id + "_ore", Ingredient.of(set.crushed), 1, set.dust, 1);
				machine(MachineRecipeKind.MACERATING, "purified_" + set.id + "_ore", Ingredient.of(set.purified), 1, set.dust, 1);
				machine(MachineRecipeKind.ORE_WASHING, "crushed_" + set.id + "_ore", Ingredient.of(set.crushed), 1, set.purified, 1,
					set.tinyDust, 2, 1F);
				machine(MachineRecipeKind.THERMAL_CENTRIFUGING, "purified_" + set.id + "_ore", Ingredient.of(set.purified), 1, set.dust, 1,
					by.tinyDust, 1, 1F);
				machine(MachineRecipeKind.THERMAL_CENTRIFUGING, "crushed_" + set.id + "_ore", Ingredient.of(set.crushed), 1, set.dust, 1,
					by.tinyDust, 1, 1F);
				if (ingot != null) {
					smeltAndBlast(set.crushed, ingot, 0.5F);
					smeltAndBlast(set.purified, ingot, 0.5F);
				}
				shapeless(RecipeCategory.MISC, set.dust).requires(set.tinyDust, 9)
					.unlockedBy("has_tiny_dust", has(set.tinyDust)).save(output, id(name(set.dust) + "_from_tiny_dust"));
			}
			// ADR-0069: IC2 classics
			Item insulatedGold = EnergyContent.CABLES.get(dev.hemicraft.energy.cable.CableType.INSULATED_GOLD).asItem();
			shapeless(RecipeCategory.REDSTONE, EnergyContent.DETECTOR_CABLE)
				.requires(insulatedGold).requires(ProcessingContent.ELECTRONIC_CIRCUIT).requires(ConventionalItemTags.REDSTONE_DUSTS)
				.unlockedBy("has_circuit", has(ProcessingContent.ELECTRONIC_CIRCUIT)).save(output, id("detector_cable"));
			shapeless(RecipeCategory.REDSTONE, EnergyContent.SPLITTER_CABLE)
				.requires(insulatedGold).requires(Items.LEVER).requires(HCTags.plates("refined_iron"))
				.unlockedBy("has_insulated_gold_cable", has(insulatedGold)).save(output, id("splitter_cable"));
			shaped(RecipeCategory.REDSTONE, EnergyContent.CHARGE_PAD)
				.define('C', ProcessingContent.ELECTRONIC_CIRCUIT).define('P', Items.HEAVY_WEIGHTED_PRESSURE_PLATE)
				.define('M', ProcessingContent.MACHINE_CASING).define('B', EnergyContent.STORAGE.get(dev.hemicraft.energy.storage.StorageTier.CESU).block())
				.pattern("CPC").pattern("CMC").pattern(" B ")
				.unlockedBy("has_machine_casing", has(ProcessingContent.MACHINE_CASING)).save(output, id("charge_pad"));
			shaped(RecipeCategory.BUILDING_BLOCKS, Materials.REINFORCED_STONE, 8)
				.define('S', Items.STONE).define('A', ProcessingContent.ADVANCED_ALLOY)
				.pattern("SSS").pattern("SAS").pattern("SSS")
				.unlockedBy("has_advanced_alloy", has(ProcessingContent.ADVANCED_ALLOY)).save(output, id("reinforced_stone"));
			shaped(RecipeCategory.BUILDING_BLOCKS, Materials.REINFORCED_GLASS, 7)
				.define('G', ConventionalItemTags.GLASS_BLOCKS_COLORLESS).define('A', ProcessingContent.ADVANCED_ALLOY)
				.pattern("GAG").pattern("GGG").pattern("GAG")
				.unlockedBy("has_advanced_alloy", has(ProcessingContent.ADVANCED_ALLOY)).save(output, id("reinforced_glass"));
			// coal to diamond
			shaped(RecipeCategory.MISC, ProcessingContent.COAL_BALL)
				.define('C', Materials.COAL_DUST).define('F', Items.FLINT)
				.pattern("CCC").pattern("CFC").pattern("CCC")
				.unlockedBy("has_coal_dust", has(Materials.COAL_DUST)).save(output, id("coal_ball"));
			machine(MachineRecipeKind.COMPRESSING, "coal_ball", Ingredient.of(ProcessingContent.COAL_BALL), 1, ProcessingContent.COMPRESSED_COAL_BALL, 1);
			shaped(RecipeCategory.MISC, ProcessingContent.COAL_CHUNK)
				.define('C', ProcessingContent.COMPRESSED_COAL_BALL).define('O', Items.OBSIDIAN)
				.pattern("CCC").pattern("COC").pattern("CCC")
				.unlockedBy("has_compressed_coal_ball", has(ProcessingContent.COMPRESSED_COAL_BALL)).save(output, id("coal_chunk"));
			machine(MachineRecipeKind.COMPRESSING, "coal_chunk", Ingredient.of(ProcessingContent.COAL_CHUNK), 1, Items.DIAMOND, 1);
		}

		private void machine(MachineRecipeKind kind, String name, Ingredient input, int count, ItemLike result, int resultCount) {
			machine(kind, name, input, count, result, resultCount, null, 0F);
		}

		private void machine(MachineRecipeKind kind, String name, Ingredient input, int count, ItemLike result, int resultCount,
				ItemLike secondary, float chance) {
			machine(kind, name, input, count, result, resultCount, secondary, 1, chance);
		}

		private void machine(MachineRecipeKind kind, String name, Ingredient input, int count, ItemLike result, int resultCount,
				ItemLike secondary, int secondaryCount, float chance) {
			Optional<MachineRecipe.Secondary> extra = secondary == null ? Optional.empty()
				: Optional.of(new MachineRecipe.Secondary(new ItemStackTemplate(secondary.asItem(), secondaryCount), chance));
			output.accept(id(kind.id() + "/" + name), new MachineRecipe(kind, new Recipe.CommonInfo(true), input, count,
				new ItemStackTemplate(result.asItem(), resultCount), extra), null);
		}

		private void macerating() {
			MachineRecipeKind m = MachineRecipeKind.MACERATING;
			for (MetalSet set : MetalSet.all()) {
				if (set.dust == null) {
					continue;
				}
				boolean ore = set.vanilla || set.ore != null;
				if (ore) {
					// Classic IC2 ore doubling: one ore or raw ore gives two crushed ores (ADR-0069).
					Item crushed = set.crushed != null ? set.crushed : set.dust;
					machine(m, set.id + "_ore", tag(HCTags.oreItems(set.id)), 1, crushed, 2);
					machine(m, "raw_" + set.id, tag(HCTags.rawMaterials(set.id)), 1, crushed, 2);
				}
				machine(m, set.id + "_ingot", tag(HCTags.ingots(set.id)), 1, set.dust, 1);
			}
			machine(m, "rusty_plating", Ingredient.of(RuinContent.RUSTY_PLATING), 1, Materials.IRON.dust, 1);
			machine(m, "derelict_machine", Ingredient.of(RuinContent.DERELICT_MACHINE), 1, Materials.IRON.dust, 4);
			machine(m, "coal", Ingredient.of(Items.COAL), 1, Materials.COAL_DUST, 1);
			machine(m, "diamond", tag(ConventionalItemTags.DIAMOND_GEMS), 1, Materials.DIAMOND_DUST, 1);
			machine(m, "obsidian", tag(ConventionalItemTags.OBSIDIANS), 1, Materials.OBSIDIAN_DUST, 2);
			machine(m, "lapis", tag(ConventionalItemTags.LAPIS_GEMS), 1, Materials.LAPIS_DUST, 1);
			machine(m, "electrotine_ingot", Ingredient.of(Materials.ELECTROTINE_INGOT), 1, Materials.ELECTROTINE_DUST, 1);
			machine(m, "cobblestone", tag(ConventionalItemTags.COBBLESTONES), 1, Items.SAND, 1);
			machine(m, "stone", Ingredient.of(Items.STONE), 1, Items.COBBLESTONE, 1);
			machine(m, "gravel", Ingredient.of(Items.GRAVEL), 1, Items.FLINT, 1);
			machine(m, "sandstone", Ingredient.of(Items.SANDSTONE), 1, Items.SAND, 4);
			machine(m, "glowstone", Ingredient.of(Items.GLOWSTONE), 1, Items.GLOWSTONE_DUST, 4);
			machine(m, "blaze_rod", Ingredient.of(Items.BLAZE_ROD), 1, Items.BLAZE_POWDER, 5);
			machine(m, "bone", Ingredient.of(Items.BONE), 1, Items.BONE_MEAL, 5);
			machine(m, "wool", tag(ItemTags.WOOL), 1, Items.STRING, 4);
			// blocks newer than the mods this one builds on (ADR-0036)
			machine(m, "sulfur", Ingredient.of(Items.SULFUR), 1, Materials.SULFUR_DUST, 2);
			machine(m, "cinnabar", Ingredient.of(Items.CINNABAR), 1, vanillaItem("red_dye"), 2, Items.REDSTONE, 0.25F);
			machine(m, "ancient_debris", Ingredient.of(Items.ANCIENT_DEBRIS), 1, Items.NETHERITE_SCRAP, 1, Items.NETHERITE_SCRAP, 0.25F);
			machine(m, "deepslate", Ingredient.of(Items.DEEPSLATE), 1, Items.COBBLED_DEEPSLATE, 1);
			machine(m, "tuff", Ingredient.of(Items.TUFF), 1, Items.GRAVEL, 1, Items.IRON_NUGGET, 0.1F);
			machine(m, "calcite", Ingredient.of(Items.CALCITE), 1, Items.BONE_MEAL, 2);
			machine(m, "dripstone_block", Ingredient.of(Items.DRIPSTONE_BLOCK), 1, Items.CLAY_BALL, 2);
			machine(m, "basalt", Ingredient.of(Items.BASALT, Items.SMOOTH_BASALT, Materials.BASALT), 1, Materials.BASALT_COBBLE, 1);
			machine(m, "red_sandstone", Ingredient.of(Items.RED_SANDSTONE), 1, Items.RED_SAND, 4);
			machine(m, "quartz_block", Ingredient.of(Items.QUARTZ_BLOCK), 1, Items.QUARTZ, 4);
			machine(m, "amethyst_block", Ingredient.of(Items.AMETHYST_BLOCK), 1, Items.AMETHYST_SHARD, 4);
			machine(m, "breeze_rod", Ingredient.of(Items.BREEZE_ROD), 1, Items.WIND_CHARGE, 6);
			shapeless(RecipeCategory.MISC, Items.GUNPOWDER, 2).requires(HCTags.dusts("sulfur")).requires(HCTags.dusts("coal")).requires(Items.BONE_MEAL)
				.unlockedBy("has_sulfur_dust", has(HCTags.dusts("sulfur"))).save(output, id("gunpowder_from_sulfur"));
		}

		private void extracting() {
			MachineRecipeKind e = MachineRecipeKind.EXTRACTING;
			machine(e, "sticky_resin", Ingredient.of(Materials.RESIN), 1, Materials.RUBBER, 3);
			machine(e, "rubber_log", tag(HCTags.RUBBER_LOGS), 1, Materials.RUBBER, 1);
			machine(e, "rubber_sapling", Ingredient.of(Materials.RUBBER_SAPLING), 1, Materials.RUBBER, 1);
			machine(e, "tnt", Ingredient.of(Items.TNT), 1, Items.GUNPOWDER, 5);
			machine(e, "resin_clump", Ingredient.of(Items.RESIN_CLUMP), 1, Materials.RUBBER, 2);
			machine(e, "mud", Ingredient.of(Items.MUD), 1, Items.CLAY, 1);
			machine(e, "magma_cream", Ingredient.of(Items.MAGMA_CREAM), 1, Items.SLIME_BALL, 1, Items.BLAZE_POWDER, 0.5F);
			machine(e, "slime_block", Ingredient.of(Items.SLIME_BLOCK), 1, Items.SLIME_BALL, 9);
		}

		private void compressing() {
			MachineRecipeKind c = MachineRecipeKind.COMPRESSING;
			for (MetalSet set : MetalSet.all()) {
				if (set.plate != null) {
					machine(c, set.id + "_plate", tag(HCTags.ingots(set.id)), 1, set.plate, 1);
				}
			}
			machine(c, "snow_block", Ingredient.of(Items.SNOW_BLOCK), 1, Items.ICE, 1);
			machine(c, "snowball", Ingredient.of(Items.SNOWBALL), 4, Items.SNOW_BLOCK, 1);
			machine(c, "ice", Ingredient.of(Items.ICE), 9, Items.PACKED_ICE, 1);
			machine(c, "packed_ice", Ingredient.of(Items.PACKED_ICE), 9, Items.BLUE_ICE, 1);
			machine(c, "red_sand", Ingredient.of(Items.RED_SAND), 4, Items.RED_SANDSTONE, 1);
			machine(c, "amethyst_shard", Ingredient.of(Items.AMETHYST_SHARD), 4, Items.AMETHYST_BLOCK, 1);
			machine(c, "cobbled_deepslate", Ingredient.of(Items.COBBLED_DEEPSLATE), 1, Items.DEEPSLATE, 1);
			machine(c, "sand", Ingredient.of(Items.SAND), 4, Items.SANDSTONE, 1);
			machine(c, "lapis_dust", Ingredient.of(Materials.LAPIS_DUST), 1, Items.LAPIS_LAZULI, 1);
			machine(c, "diamond_dust", Ingredient.of(Materials.DIAMOND_DUST), 1, Items.DIAMOND, 1);
			machine(c, "glowstone_dust", Ingredient.of(Items.GLOWSTONE_DUST), 4, Items.GLOWSTONE, 1);
			machine(c, "blaze_powder", Ingredient.of(Items.BLAZE_POWDER), 4, Items.BLAZE_ROD, 1);
			machine(c, "advanced_alloy", Ingredient.of(ProcessingContent.MIXED_METAL_INGOT), 1, ProcessingContent.ADVANCED_ALLOY, 1);
			machine(c, "carbon_plate", Ingredient.of(ProcessingContent.RAW_CARBON_MESH), 1, ProcessingContent.CARBON_PLATE, 1);
		}

		// ------------------------------------------------------------ logistics (Phase 6)

		private void logistics() {
			// IC2 materials (ADR-0065)
			pipe(PipeType.WOODEN, ConventionalItemTags.COPPER_INGOTS);
			pipe(PipeType.COBBLESTONE, Materials.TIN.ingot);
			pipe(PipeType.STONE, Materials.BRONZE.ingot);
			pipe(PipeType.SANDSTONE, HCTags.RUBBER);
			pipe(PipeType.IRON, Materials.REFINED_IRON.ingot);
			pipe(PipeType.GOLD, ConventionalItemTags.GOLD_INGOTS);
			pipe(PipeType.DIAMOND, ConventionalItemTags.DIAMOND_GEMS);
			pipe(PipeType.EMERALD, ConventionalItemTags.EMERALD_GEMS);
			pipe(PipeType.OBSIDIAN, Items.OBSIDIAN);
			pipe(PipeType.CLAY, Materials.LEAD.ingot);
			shaped(RecipeCategory.TRANSPORTATION, LogisticsContent.ITEM_PIPES.get(PipeType.VOID), 8)
				.define('D', ConventionalItemTags.BLACK_DYES).define('G', Items.GLASS).define('R', ConventionalItemTags.REDSTONE_DUSTS)
				.pattern("DGR")
				.unlockedBy("has_glass", has(Items.GLASS))
				.save(output, id(PipeType.VOID.id()));
			// fluid pipes: an item pipe sealed with sticky resin, or eight around a piece of rubber
			LogisticsContent.FLUID_PIPES.forEach((type, block) -> shapeless(RecipeCategory.TRANSPORTATION, block)
				.requires(LogisticsContent.ITEM_PIPES.get(type)).requires(Materials.RESIN)
				.unlockedBy("has_pipe", has(LogisticsContent.ITEM_PIPES.get(type)))
				.save(output, id(type.fluidId())));
			LogisticsContent.FLUID_PIPES.forEach((type, block) -> shaped(RecipeCategory.TRANSPORTATION, block, 8)
				.define('P', LogisticsContent.ITEM_PIPES.get(type)).define('R', HCTags.RUBBER)
				.pattern("PPP").pattern("PRP").pattern("PPP")
				.unlockedBy("has_pipe", has(LogisticsContent.ITEM_PIPES.get(type)))
				.save(output, id(type.fluidId() + "_from_rubber")));
			shaped(RecipeCategory.TRANSPORTATION, LogisticsContent.TANK)
				.define('G', Items.GLASS)
				.pattern("GGG").pattern("G G").pattern("GGG")
				.unlockedBy("has_glass", has(Items.GLASS))
				.save(output, id("tank"));
			shaped(RecipeCategory.TRANSPORTATION, LogisticsContent.BULK_CRATE)
				.define('L', ItemTags.LOGS).define('P', HCTags.plates("refined_iron")).define('C', ConventionalItemTags.WOODEN_CHESTS)
				.pattern("LPL").pattern("PCP").pattern("LPL")
				.unlockedBy("has_refined_iron_plate", has(HCTags.plates("refined_iron")))
				.save(output, id("bulk_crate"));
			shaped(RecipeCategory.TRANSPORTATION, LogisticsContent.PUMP)
				.define('B', Items.BUCKET).define('t', HCTags.gears("tin")).define('C', ProcessingContent.MACHINE_CASING)
				.define('T', LogisticsContent.TANK)
				.pattern(" B ").pattern("tCt").pattern(" T ")
				.unlockedBy("has_tank", has(LogisticsContent.TANK))
				.save(output, id("pump"));
			shaped(RecipeCategory.TRANSPORTATION, LogisticsContent.FLOOD_GATE)
				.define('B', Items.IRON_BARS).define('I', ConventionalItemTags.IRON_INGOTS).define('T', LogisticsContent.TANK)
				.pattern("IBI").pattern("BTB").pattern("IBI")
				.unlockedBy("has_tank", has(LogisticsContent.TANK))
				.save(output, id("flood_gate"));
			shaped(RecipeCategory.REDSTONE, LogisticsContent.REFINERY.block())
				.define('I', ConventionalItemTags.IRON_INGOTS).define('T', LogisticsContent.TANK).define('C', ProcessingContent.MACHINE_CASING)
				.define('g', Materials.GOLD.gear)
				.pattern("ITI").pattern("TCT").pattern("IgI")
				.unlockedBy("has_tank", has(LogisticsContent.TANK))
				.save(output, id("refinery"));
			// quarry and mining well (BuildCraft layouts; the mining well also stands in for the IC2 miner)
			shaped(RecipeCategory.REDSTONE, LogisticsContent.QUARRY.block())
				.define('i', Materials.IRON.gear).define('g', Materials.GOLD.gear).define('d', Materials.DIAMOND_GEAR)
				.define('P', Items.DIAMOND_PICKAXE).define('C', ProcessingContent.ADVANCED_MACHINE_CASING)
				.pattern("iCi").pattern("gPg").pattern("dgd")
				.unlockedBy("has_diamond_gear", has(Materials.DIAMOND_GEAR))
				.save(output, id("quarry"));
			shaped(RecipeCategory.REDSTONE, LogisticsContent.MINING_WELL.block())
				.define('I', ConventionalItemTags.IRON_INGOTS).define('R', ConventionalItemTags.REDSTONE_DUSTS)
				.define('g', Materials.IRON.gear).define('P', Items.IRON_PICKAXE).define('C', ProcessingContent.MACHINE_CASING)
				.pattern("IRI").pattern("gCg").pattern("IPI")
				.unlockedBy("has_iron_gear", has(Materials.IRON.gear))
				.save(output, id("mining_well"));
			shaped(RecipeCategory.REDSTONE, LogisticsContent.FARMING_MACHINE.block())
				.define('H', Items.IRON_HOE).define('A', Items.IRON_AXE).define('T', Materials.TREETAP).define('C', ProcessingContent.ELECTRONIC_CIRCUIT)
				.define('M', ProcessingContent.MACHINE_CASING).define('g', Materials.IRON.gear)
				.pattern("HTA").pattern("CMC").pattern("ggg")
				.unlockedBy("has_machine_casing", has(ProcessingContent.MACHINE_CASING))
				.save(output, id("farming_machine"));
			shaped(RecipeCategory.REDSTONE, LogisticsContent.FILLER.block())
				.define('L', LogisticsContent.LANDMARK).define('C', ProcessingContent.ELECTRONIC_CIRCUIT)
				.define('M', ProcessingContent.MACHINE_CASING).define('g', Materials.GOLD.gear).define('H', Items.CHEST)
				.pattern("gLg").pattern("CMC").pattern("gHg")
				.unlockedBy("has_landmark", has(LogisticsContent.LANDMARK))
				.save(output, id("filler"));
			shaped(RecipeCategory.REDSTONE, LogisticsContent.LANDMARK, 4)
				.define('L', ConventionalItemTags.LAPIS_GEMS).define('T', Items.REDSTONE_TORCH)
				.pattern("L").pattern("T")
				.unlockedBy("has_lapis", has(ConventionalItemTags.LAPIS_GEMS))
				.save(output, id("landmark"));
			shaped(RecipeCategory.REDSTONE, LogisticsContent.AUTO_CRAFTER.block())
				.define('g', Materials.STONE_GEAR).define('T', Items.CRAFTING_TABLE).define('C', ProcessingContent.MACHINE_CASING)
				.pattern(" g ").pattern("gTg").pattern(" C ")
				.unlockedBy("has_stone_gear", has(Materials.STONE_GEAR))
				.save(output, id("auto_crafter"));
			redstone();
			// semifluid generator: a generator with a tank (ADR-0065); the redstone engine is no longer made
			shaped(RecipeCategory.REDSTONE, LogisticsContent.COMBUSTION_ENGINE.block())
				.define('P', Materials.REFINED_IRON.plate).define('T', LogisticsContent.TANK).define('C', ProcessingContent.MACHINE_CASING)
				.define('G', EnergyContent.GENERATOR.block())
				.pattern("PTP").pattern("PCP").pattern("PGP")
				.unlockedBy("has_generator", has(EnergyContent.GENERATOR.block()))
				.save(output, id("combustion_engine"));
		}

		/** Project Red wires: red alloy, coloured insulated wire (wool around red alloy) and bundled cables. */
		private void redstone() {
			ItemLike redAlloy = dev.hemicraft.redstone.RedstoneContent.RED_ALLOY_WIRE.item();
			shaped(RecipeCategory.REDSTONE, redAlloy, 12)
				.define('R', Materials.RED_ALLOY_INGOT)
				.pattern("RRR")
				.unlockedBy("has_red_alloy", has(Materials.RED_ALLOY_INGOT))
				.save(output, id("red_alloy_wire"));
			java.util.List<ItemLike> insulated = new java.util.ArrayList<>();
			for (net.minecraft.world.item.DyeColor color : net.minecraft.world.item.DyeColor.values()) {
				ItemLike wire = dev.hemicraft.redstone.RedstoneContent.INSULATED_WIRES.get(color).item();
				insulated.add(wire);
				shaped(RecipeCategory.REDSTONE, wire, 12)
					.define('W', vanillaItem(color.getName() + "_wool")).define('R', redAlloy)
					.pattern("WRW").pattern("WRW").pattern("WRW")
					.unlockedBy("has_red_alloy_wire", has(redAlloy))
					.save(output, id(color.getName() + "_insulated_wire"));
				ItemLike cable = dev.hemicraft.redstone.RedstoneContent.BUNDLED_CABLES.get(color).item();
				shapeless(RecipeCategory.REDSTONE, cable)
					.requires(dev.hemicraft.redstone.RedstoneContent.BUNDLED_CABLE.item())
					.requires(vanillaItem(color.getName() + "_dye"))
					.unlockedBy("has_bundled_cable", has(dev.hemicraft.redstone.RedstoneContent.BUNDLED_CABLE.item()))
					.save(output, id(color.getName() + "_bundled_cable"));
			}
			shaped(RecipeCategory.REDSTONE, dev.hemicraft.redstone.RedstoneContent.BUNDLED_CABLE.item(), 2)
				.define('S', Items.STRING).define('W', Ingredient.of(insulated.stream().map(ItemLike::asItem)))
				.pattern("SWS").pattern("WWW").pattern("SWS")
				.unlockedBy("has_red_alloy_wire", has(redAlloy))
				.save(output, id("bundled_cable"));
			gatesAndLamps(redAlloy);
			automation();
			electricTools();
			components();
			armor();
			matter();
			nuclear();
			teleport();
			shapeless(RecipeCategory.MISC, dev.hemicraft.guide.GuideContent.MANUAL).requires(Items.BOOK).requires(Items.COPPER_INGOT)
				.unlockedBy("has_copper_ingot", has(Items.COPPER_INGOT)).save(output, id("engineers_manual"));
		}

		/** Phase 9 teleporter (ADR-0025). */
		private void teleport() {
			ItemLike transmitter = dev.hemicraft.teleport.TeleportContent.FREQUENCY_TRANSMITTER;
			shapeless(RecipeCategory.REDSTONE, transmitter).requires(ProcessingContent.ELECTRONIC_CIRCUIT)
				.requires(dev.hemicraft.energy.EnergyContent.CABLES.get(dev.hemicraft.energy.cable.CableType.INSULATED_COPPER))
				.unlockedBy("has_electronic_circuit", has(ProcessingContent.ELECTRONIC_CIRCUIT))
				.save(output, id("frequency_transmitter"));
			shaped(RecipeCategory.REDSTONE, dev.hemicraft.teleport.TeleportContent.TELEPORTER)
				.define('C', ProcessingContent.ADVANCED_CIRCUIT).define('F', transmitter)
				.define('G', dev.hemicraft.energy.EnergyContent.CABLES.get(dev.hemicraft.energy.cable.CableType.GLASS_FIBRE))
				.define('A', ProcessingContent.ADVANCED_MACHINE_CASING).define('D', Items.DIAMOND)
				.pattern("CFC").pattern("GAG").pattern("CDC")
				.unlockedBy("has_frequency_transmitter", has(transmitter)).save(output, id("teleporter"));
		}

		/** Phase 9 nuclear reactor and its components (ADR-0023), IC2-like recipes. */
		private void nuclear() {
			ItemLike lead = Materials.LEAD.plate;
			ItemLike iron = Materials.IRON.plate;
			ItemLike copper = Materials.COPPER.plate;
			ItemLike tin = Materials.TIN.plate;
			ItemLike gold = Materials.GOLD.plate;
			ItemLike uranium = Materials.URANIUM.ingot;
			ItemLike plutonium = NuclearContent.PLUTONIUM;
			ItemLike circuit = ProcessingContent.ELECTRONIC_CIRCUIT;
			ItemLike alloy = ProcessingContent.ADVANCED_ALLOY;
			ItemLike chamber = NuclearContent.REACTOR_CHAMBER;

			nuclearShaped(chamber, 1, Map.of('L', lead, 'C', ProcessingContent.MACHINE_CASING), " L ", "LCL", " L ");
			nuclearShaped(NuclearContent.NUCLEAR_REACTOR.block(), 1, Map.of('L', lead, 'C', chamber,
				'G', EnergyContent.GENERATOR.block(), 'A', ProcessingContent.ADVANCED_CIRCUIT), "LCL", "CGC", "LAL");

			nuclearShaped(NuclearContent.URANIUM_FUEL_ROD, 1, Map.of('L', lead, 'U', uranium), "L", "U", "L");
			nuclearShaped(NuclearContent.DUAL_URANIUM_FUEL_ROD, 1, Map.of('R', NuclearContent.URANIUM_FUEL_ROD, 'I', iron), "RIR");
			nuclearShaped(NuclearContent.QUAD_URANIUM_FUEL_ROD, 1, Map.of('D', NuclearContent.DUAL_URANIUM_FUEL_ROD, 'I', iron), "D", "I", "D");
			nuclearShaped(NuclearContent.MOX_FUEL_ROD, 1, Map.of('L', lead, 'U', uranium, 'P', plutonium), " L ", "PUP", " L ");
			nuclearShaped(NuclearContent.DUAL_MOX_FUEL_ROD, 1, Map.of('R', NuclearContent.MOX_FUEL_ROD, 'I', iron), "RIR");
			nuclearShaped(NuclearContent.QUAD_MOX_FUEL_ROD, 1, Map.of('D', NuclearContent.DUAL_MOX_FUEL_ROD, 'I', iron), "D", "I", "D");
			MachineRecipeKind m = MachineRecipeKind.MACERATING;
			machine(m, "depleted_uranium_fuel_rod", Ingredient.of(NuclearContent.DEPLETED_URANIUM_FUEL_ROD), 1, plutonium, 1);
			machine(m, "depleted_dual_uranium_fuel_rod", Ingredient.of(NuclearContent.DEPLETED_DUAL_URANIUM_FUEL_ROD), 1, plutonium, 2);
			machine(m, "depleted_quad_uranium_fuel_rod", Ingredient.of(NuclearContent.DEPLETED_QUAD_URANIUM_FUEL_ROD), 1, plutonium, 4);
			machine(m, "depleted_mox_fuel_rod", Ingredient.of(NuclearContent.DEPLETED_MOX_FUEL_ROD), 1, plutonium, 1);
			machine(m, "depleted_dual_mox_fuel_rod", Ingredient.of(NuclearContent.DEPLETED_DUAL_MOX_FUEL_ROD), 1, plutonium, 2);
			machine(m, "depleted_quad_mox_fuel_rod", Ingredient.of(NuclearContent.DEPLETED_QUAD_MOX_FUEL_ROD), 1, plutonium, 4);

			nuclearShaped(NuclearContent.NEUTRON_REFLECTOR, 1, Map.of('T', Materials.TIN.dust, 'C', Materials.COAL_DUST, 'P', copper),
				"TCT", "CPC", "TCT");
			nuclearShaped(NuclearContent.THICK_NEUTRON_REFLECTOR, 1, Map.of('P', copper, 'R', NuclearContent.NEUTRON_REFLECTOR),
				"PRP", "RPR", "PRP");
			nuclearShaped(NuclearContent.IRIDIUM_NEUTRON_REFLECTOR, 1, Map.of('T', NuclearContent.THICK_NEUTRON_REFLECTOR,
				'I', ProcessingContent.IRIDIUM_PLATE), "TTT", "TIT", "TTT");

			nuclearShaped(NuclearContent.HEAT_VENT, 1, Map.of('I', iron, 'B', Items.IRON_BARS), "IBI", "B B", "IBI");
			nuclearShaped(NuclearContent.REACTOR_HEAT_VENT, 1, Map.of('C', copper, 'V', NuclearContent.HEAT_VENT), "CVC");
			nuclearShaped(NuclearContent.OVERCLOCKED_HEAT_VENT, 1, Map.of('G', gold, 'R', NuclearContent.REACTOR_HEAT_VENT), " G ", "GRG", " G ");
			nuclearShaped(NuclearContent.ADVANCED_HEAT_VENT, 1, Map.of('B', Items.IRON_BARS, 'V', NuclearContent.HEAT_VENT, 'D', Items.DIAMOND),
				"BVB", "BDB", "BVB");
			nuclearShaped(NuclearContent.COMPONENT_HEAT_VENT, 1, Map.of('B', Items.IRON_BARS, 'T', tin, 'V', NuclearContent.HEAT_VENT),
				"BTB", "TVT", "BTB");

			nuclearShaped(NuclearContent.HEAT_EXCHANGER, 1, Map.of('T', tin, 'C', circuit, 'P', copper), "TCT", "PPP", "TTT");
			nuclearShaped(NuclearContent.ADVANCED_HEAT_EXCHANGER, 1, Map.of('L', Items.LAPIS_LAZULI, 'C', circuit,
				'E', NuclearContent.HEAT_EXCHANGER, 'P', copper), "LCL", "EPE", "LCL");
			nuclearShaped(NuclearContent.REACTOR_HEAT_EXCHANGER, 1, Map.of('P', copper, 'E', NuclearContent.HEAT_EXCHANGER),
				"PPP", "PEP", "PPP");
			nuclearShaped(NuclearContent.COMPONENT_HEAT_EXCHANGER, 1, Map.of('G', gold, 'E', NuclearContent.HEAT_EXCHANGER),
				" G ", "GEG", " G ");

			nuclearShaped(NuclearContent.COOLANT_CELL_10K, 1, Map.of('T', tin, 'W', Items.WATER_BUCKET), " T ", "TWT", " T ");
			nuclearShaped(NuclearContent.COOLANT_CELL_30K, 1, Map.of('T', tin, 'C', NuclearContent.COOLANT_CELL_10K), "TTT", "CCC", "TTT");
			nuclearShaped(NuclearContent.COOLANT_CELL_60K, 1, Map.of('T', tin, 'C', NuclearContent.COOLANT_CELL_30K, 'I', iron),
				"TCT", "TIT", "TCT");

			shapeless(RecipeCategory.MISC, NuclearContent.REACTOR_PLATING).requires(lead).requires(alloy)
				.unlockedBy("has_advanced_alloy", has(alloy)).save(output, id("reactor_plating"));
			shapeless(RecipeCategory.MISC, NuclearContent.HEAT_CAPACITY_REACTOR_PLATING).requires(NuclearContent.REACTOR_PLATING)
				.requires(copper, 2).unlockedBy("has_reactor_plating", has(NuclearContent.REACTOR_PLATING))
				.save(output, id("heat_capacity_reactor_plating"));
			shapeless(RecipeCategory.MISC, NuclearContent.CONTAINMENT_REACTOR_PLATING).requires(NuclearContent.REACTOR_PLATING)
				.requires(alloy).requires(Materials.OBSIDIAN_DUST, 2).unlockedBy("has_reactor_plating", has(NuclearContent.REACTOR_PLATING))
				.save(output, id("containment_reactor_plating"));
		}

		private void nuclearShaped(ItemLike result, int count, Map<Character, ItemLike> keys, String... rows) {
			var builder = shaped(RecipeCategory.REDSTONE, result, count);
			new TreeMap<>(keys).forEach(builder::define);
			for (String row : rows) {
				builder.pattern(row);
			}
			builder.unlockedBy("has_lead_plate", has(Materials.LEAD.plate))
				.save(output, id(BuiltInRegistries.ITEM.getKey(result.asItem()).getPath()));
		}

		/** Phase 9 mass fabricator and UU matter recipes (ADR-0022); every pattern shape is used once. */
		private void matter() {
			shaped(RecipeCategory.REDSTONE, dev.hemicraft.matter.MatterContent.MASS_FABRICATOR.block())
				.define('G', Items.GLOWSTONE_DUST).define('C', ProcessingContent.ADVANCED_CIRCUIT)
				.define('M', ProcessingContent.ADVANCED_MACHINE_CASING).define('L', EnergyContent.LAPOTRON_CRYSTAL)
				.pattern("GCG").pattern("MLM").pattern("GCG")
				.unlockedBy("has_advanced_machine_casing", has(ProcessingContent.ADVANCED_MACHINE_CASING))
				.save(output, id("mass_fabricator"));
			uu(ProcessingContent.IRIDIUM_ORE, 1, "UUU", " U ", "UUU");
			uu(Items.DIAMOND, 1, "UUU", "UUU", "UUU");
			uu(Items.IRON_ORE, 2, "U U", " U ", "U U");
			uu(Items.GOLD_ORE, 2, " U ", "UUU", " U ");
			uu(Items.COPPER_ORE, 5, "UU", "UU");
			uu(Materials.TIN.ore, 5, "U U");
			uu(Materials.URANIUM.ore, 1, "UUU", "U U", "UUU");
			uu(Items.COAL, 20, "UUU");
			uu(Items.REDSTONE, 24, " U ", "UUU");
			uu(Items.LAPIS_LAZULI, 9, "U", "U");
			uu(Items.GLOWSTONE_DUST, 8, " U ", "U U", "UUU");
			uu(Items.OBSIDIAN, 12, "U U", "U U", "U U");
			uu(Items.OAK_LOG, 8, "U", "U", "U");
			uu(Items.COBBLESTONE, 16, "U");
			uu(Items.GRASS_BLOCK, 16, "UU");
			uu(Items.FEATHER, 32, "U", " ", "U");
			uu(Items.INK_SAC, 48, "UUU", "U U");
			uu(Items.CACTUS, 48, "U U", "UUU");
			uu(Items.SUGAR_CANE, 48, "UUU", "UUU");
			uu(Items.GUNPOWDER, 15, " U ", "U U", " U ");
			uu(Items.FLINT, 32, "U U", "   ", "U U");
		}

		private void uu(ItemLike result, int count, String... rows) {
			var builder = shaped(RecipeCategory.MISC, result, count).define('U', dev.hemicraft.matter.MatterContent.UU_MATTER);
			for (String row : rows) {
				builder.pattern(row);
			}
			builder.unlockedBy("has_uu_matter", has(dev.hemicraft.matter.MatterContent.UU_MATTER))
				.save(output, id("uu/" + BuiltInRegistries.ITEM.getKey(result.asItem()).getPath()));
		}

		/** Phase 9 crafting components (ADR-0021), IC2 recipes. */
		private void components() {
			shaped(RecipeCategory.MISC, ProcessingContent.MIXED_METAL_INGOT, 2)
				.define('I', HCTags.plates("refined_iron")).define('B', HCTags.plates("bronze")).define('T', HCTags.plates("tin"))
				.pattern("III").pattern("BBB").pattern("TTT")
				.unlockedBy("has_bronze_plate", has(HCTags.plates("bronze")))
				.save(output, id("mixed_metal_ingot"));
			shaped(RecipeCategory.MISC, ProcessingContent.RAW_CARBON_FIBRE)
				.define('C', Materials.COAL_DUST)
				.pattern("CC").pattern("CC")
				.unlockedBy("has_coal_dust", has(Materials.COAL_DUST))
				.save(output, id("raw_carbon_fibre"));
			shapeless(RecipeCategory.MISC, ProcessingContent.RAW_CARBON_MESH)
				.requires(ProcessingContent.RAW_CARBON_FIBRE, 2)
				.unlockedBy("has_raw_carbon_fibre", has(ProcessingContent.RAW_CARBON_FIBRE))
				.save(output, id("raw_carbon_mesh"));
			shaped(RecipeCategory.MISC, ProcessingContent.IRIDIUM_PLATE)
				.define('I', ProcessingContent.IRIDIUM_ORE).define('A', ProcessingContent.ADVANCED_ALLOY).define('D', Items.DIAMOND)
				.pattern("IAI").pattern("ADA").pattern("IAI")
				.unlockedBy("has_iridium_ore", has(ProcessingContent.IRIDIUM_ORE))
				.save(output, id("iridium_plate"));
		}

		/** Phase 9 armour and packs (ADR-0021). */
		private void armor() {
			ItemLike carbon = ProcessingContent.CARBON_PLATE;
			ItemLike crystal = EnergyContent.ENERGY_CRYSTAL;
			ItemLike iridium = ProcessingContent.IRIDIUM_PLATE;
			ItemLike lapotron = EnergyContent.LAPOTRON_CRYSTAL;
			ItemLike advancedCircuit = ProcessingContent.ADVANCED_CIRCUIT;
			shaped(RecipeCategory.COMBAT, ToolsContent.NANO_HELMET)
				.define('C', carbon).define('E', crystal).define('G', Items.GLASS)
				.pattern("CEC").pattern("CGC")
				.unlockedBy("has_carbon_plate", has(carbon)).save(output, id("nano_helmet"));
			shaped(RecipeCategory.COMBAT, ToolsContent.NANO_CHESTPLATE)
				.define('C', carbon).define('E', crystal)
				.pattern("C C").pattern("CEC").pattern("CCC")
				.unlockedBy("has_carbon_plate", has(carbon)).save(output, id("nano_chestplate"));
			shaped(RecipeCategory.COMBAT, ToolsContent.NANO_LEGGINGS)
				.define('C', carbon).define('E', crystal)
				.pattern("CEC").pattern("C C").pattern("C C")
				.unlockedBy("has_carbon_plate", has(carbon)).save(output, id("nano_leggings"));
			shaped(RecipeCategory.COMBAT, ToolsContent.NANO_BOOTS)
				.define('C', carbon).define('E', crystal)
				.pattern("C C").pattern("CEC")
				.unlockedBy("has_carbon_plate", has(carbon)).save(output, id("nano_boots"));
			shaped(RecipeCategory.COMBAT, ToolsContent.NANO_SABER)
				.define('G', Items.GLOWSTONE_DUST).define('C', carbon).define('E', crystal).define('A', ProcessingContent.ADVANCED_ALLOY)
				.pattern(" G ").pattern("AGA").pattern("CEC")
				.unlockedBy("has_energy_crystal", has(crystal)).save(output, id("nano_saber"));
			quantum(ToolsContent.QUANTUM_HELMET, ToolsContent.NANO_HELMET, "ILI", "ANA", null);
			quantum(ToolsContent.QUANTUM_CHESTPLATE, ToolsContent.NANO_CHESTPLATE, "ANA", "ILI", "IAI");
			quantum(ToolsContent.QUANTUM_LEGGINGS, ToolsContent.NANO_LEGGINGS, "ILI", "INI", "A A");
			quantum(ToolsContent.QUANTUM_BOOTS, ToolsContent.NANO_BOOTS, "INI", "ALA", null);

			ItemLike circuit = ProcessingContent.ELECTRONIC_CIRCUIT;
			shaped(RecipeCategory.TOOLS, ToolsContent.BATPACK)
				.define('B', EnergyContent.RE_BATTERY).define('C', circuit).define('T', HCTags.ingots("tin"))
				.pattern("BCB").pattern("BTB").pattern("B B")
				.unlockedBy("has_re_battery", has(EnergyContent.RE_BATTERY)).save(output, id("batpack"));
			shaped(RecipeCategory.TOOLS, ToolsContent.ADVANCED_BATPACK)
				.define('B', EnergyContent.ADVANCED_RE_BATTERY).define('C', advancedCircuit).define('P', ToolsContent.BATPACK)
				.pattern("BCB").pattern("BPB")
				.unlockedBy("has_batpack", has(ToolsContent.BATPACK)).save(output, id("advanced_batpack"));
			shaped(RecipeCategory.TOOLS, ToolsContent.LAPPACK)
				.define('L', Items.LAPIS_BLOCK).define('A', advancedCircuit).define('P', ToolsContent.ADVANCED_BATPACK)
				.define('C', lapotron)
				.pattern("LAL").pattern("LPL").pattern("LCL")
				.unlockedBy("has_advanced_batpack", has(ToolsContent.ADVANCED_BATPACK)).save(output, id("lappack"));
			ItemLike batbox = EnergyContent.STORAGE.get(dev.hemicraft.energy.storage.StorageTier.BATBOX).block();
			shaped(RecipeCategory.TOOLS, ToolsContent.JETPACK)
				.define('I', HCTags.plates("refined_iron")).define('A', advancedCircuit).define('B', batbox)
				.define('G', Items.GLOWSTONE_DUST)
				.pattern("IAI").pattern("IBI").pattern("G G")
				.unlockedBy("has_advanced_circuit", has(advancedCircuit)).save(output, id("electric_jetpack"));
		}

		/** Quantum piece: iridium plates (I), a lapotron crystal (L), advanced circuits (A) round the nano piece (N). */
		private void quantum(ItemLike result, ItemLike nano, String top, String middle, String bottom) {
			var builder = shaped(RecipeCategory.COMBAT, result)
				.define('I', ProcessingContent.IRIDIUM_PLATE).define('L', EnergyContent.LAPOTRON_CRYSTAL)
				.define('A', ProcessingContent.ADVANCED_CIRCUIT).define('N', nano)
				.pattern(top).pattern(middle);
			if (bottom != null) {
				builder.pattern(bottom);
			}
			builder.unlockedBy("has_iridium_plate", has(ProcessingContent.IRIDIUM_PLATE))
				.save(output, id(BuiltInRegistries.ITEM.getKey(result.asItem()).getPath()));
		}

		/** Phase 9 electric tools (ADR-0020): refined iron bodies, an electronic circuit and an RE-battery. */
		private void electricTools() {
			ItemLike iron = Materials.REFINED_IRON.ingot;
			ItemLike circuit = ProcessingContent.ELECTRONIC_CIRCUIT;
			ItemLike battery = EnergyContent.RE_BATTERY;
			shaped(RecipeCategory.TOOLS, ToolsContent.MINING_DRILL)
				.define('I', iron).define('C', circuit).define('B', battery)
				.pattern(" I ").pattern("ICI").pattern("IBI")
				.unlockedBy("has_re_battery", has(battery))
				.save(output, id("mining_drill"));
			shaped(RecipeCategory.TOOLS, ToolsContent.DIAMOND_DRILL)
				.define('D', Items.DIAMOND).define('M', ToolsContent.MINING_DRILL)
				.pattern(" D ").pattern("DMD")
				.unlockedBy("has_mining_drill", has(ToolsContent.MINING_DRILL))
				.save(output, id("diamond_drill"));
			shaped(RecipeCategory.TOOLS, ToolsContent.CHAINSAW)
				.define('I', iron).define('C', circuit).define('B', battery)
				.pattern(" II").pattern("ICI").pattern("BI ")
				.unlockedBy("has_re_battery", has(battery))
				.save(output, id("chainsaw"));
			shapeless(RecipeCategory.TOOLS, ToolsContent.ELECTRIC_WRENCH)
				.requires(CoreItems.WRENCH).requires(circuit).requires(battery)
				.unlockedBy("has_re_battery", has(battery))
				.save(output, id("electric_wrench"));
			shapeless(RecipeCategory.TOOLS, ToolsContent.ELECTRIC_TREETAP)
				.requires(Materials.TREETAP).requires(circuit).requires(battery)
				.unlockedBy("has_re_battery", has(battery))
				.save(output, id("electric_treetap"));
			shaped(RecipeCategory.TOOLS, ToolsContent.OD_SCANNER)
				.define('G', Items.GLOWSTONE_DUST).define('C', circuit).define('B', battery).define('I', iron)
				.pattern(" G ").pattern("CBC").pattern("III")
				.unlockedBy("has_re_battery", has(battery))
				.save(output, id("od_scanner"));
			shaped(RecipeCategory.TOOLS, ToolsContent.OV_SCANNER)
				.define('G', Items.GOLD_INGOT).define('A', ProcessingContent.ADVANCED_CIRCUIT).define('S', ToolsContent.OD_SCANNER)
				.define('B', EnergyContent.ADVANCED_RE_BATTERY)
				.pattern("GAG").pattern("GSG").pattern("GBG")
				.unlockedBy("has_od_scanner", has(ToolsContent.OD_SCANNER))
				.save(output, id("ov_scanner"));
			shaped(RecipeCategory.TOOLS, ToolsContent.MINING_LASER)
				.define('U', Materials.RUBY.gem).define('R', Items.REDSTONE).define('E', EnergyContent.ENERGY_CRYSTAL)
				.define('A', ProcessingContent.ADVANCED_ALLOY).define('C', ProcessingContent.ADVANCED_CIRCUIT)
				.pattern("URE").pattern("AAC").pattern(" AA")
				.unlockedBy("has_energy_crystal", has(EnergyContent.ENERGY_CRYSTAL))
				.save(output, id("mining_laser"));
			shaped(RecipeCategory.TOOLS, ToolsContent.WIND_METER)
				.define('I', Items.IRON_INGOT).define('C', circuit).define('B', battery).define('W', ItemTags.WOOL)
				.pattern(" W ").pattern("ICI").pattern("IBI")
				.unlockedBy("has_re_battery", has(battery))
				.save(output, id("wind_meter"));
			shaped(RecipeCategory.TOOLS, dev.hemicraft.logistics.terminal.TerminalContent.WIRELESS_TERMINAL)
				.define('E', Items.ENDER_PEARL).define('A', ProcessingContent.ADVANCED_CIRCUIT).define('I', Items.IRON_INGOT)
				.define('T', dev.hemicraft.logistics.terminal.TerminalContent.TERMINAL).define('B', EnergyContent.ADVANCED_RE_BATTERY)
				.pattern(" E ").pattern("ATA").pattern("IBI")
				.unlockedBy("has_storage_terminal", has(dev.hemicraft.logistics.terminal.TerminalContent.TERMINAL))
				.save(output, id("wireless_terminal"));
		}

		/** Phase 8 automation (ADR-0017): breaker and deployer from cobblestone like their dispenser cousin. */
		private void automation() {
			shaped(RecipeCategory.REDSTONE, PlantContent.PLANT.block())
				.define('A', ProcessingContent.ADVANCED_CIRCUIT).define('M', ProcessingContent.ADVANCED_MACHINE_CASING).define('g', Materials.GOLD.gear)
				.define('D', Items.DIAMOND).define('L', ProcessingContent.ADVANCED_ALLOY)
				.pattern("LDL").pattern("AMA").pattern("gLg")
				.unlockedBy("has_advanced_machine_casing", has(ProcessingContent.ADVANCED_MACHINE_CASING))
				.save(output, id("industrial_plant"));
			shaped(RecipeCategory.REDSTONE, PlantContent.PORT, 2)
				.define('M', ProcessingContent.ADVANCED_MACHINE_CASING).define('H', Items.HOPPER).define('C', ProcessingContent.MACHINE_CASING)
				.pattern("CHM")
				.unlockedBy("has_industrial_plant", has(PlantContent.PLANT.block()))
				.save(output, id("plant_port"));
			shaped(RecipeCategory.REDSTONE, TerminalContent.TERMINAL)
				.define('G', Items.GLASS_PANE).define('A', ProcessingContent.ADVANCED_CIRCUIT).define('M', ProcessingContent.MACHINE_CASING)
				.define('T', Items.CRAFTING_TABLE).define('C', ConventionalItemTags.CHESTS)
				.pattern("GGG").pattern("AMA").pattern("CTC")
				.unlockedBy("has_advanced_circuit", has(ProcessingContent.ADVANCED_CIRCUIT))
				.save(output, id("storage_terminal"));
			shaped(RecipeCategory.REDSTONE, EnergyContent.ENERGY_MONITOR)
				.define('G', Items.GLASS_PANE).define('C', ProcessingContent.ELECTRONIC_CIRCUIT).define('M', ProcessingContent.MACHINE_CASING)
				.define('R', Items.REDSTONE)
				.pattern("GGG").pattern("CMC").pattern("RRR")
				.unlockedBy("has_machine_casing", has(ProcessingContent.MACHINE_CASING))
				.save(output, id("energy_monitor"));
			shaped(RecipeCategory.REDSTONE, dev.hemicraft.automation.AutomationContent.BLOCK_BREAKER)
				.define('C', Items.COBBLESTONE).define('P', Items.IRON_PICKAXE).define('R', Items.REDSTONE)
				.pattern("CCC").pattern("CPC").pattern("CRC")
				.unlockedBy("has_iron_pickaxe", has(Items.IRON_PICKAXE))
				.save(output, id("block_breaker"));
			shaped(RecipeCategory.REDSTONE, dev.hemicraft.automation.AutomationContent.DEPLOYER)
				.define('C', Items.COBBLESTONE).define('T', Items.CHEST).define('P', Items.PISTON).define('R', Items.REDSTONE)
				.pattern("CTC").pattern("CPC").pattern("CRC")
				.unlockedBy("has_piston", has(Items.PISTON))
				.save(output, id("deployer"));
			shaped(RecipeCategory.REDSTONE, dev.hemicraft.automation.AutomationContent.PIPE_GATE)
				.define('R', Items.REDSTONE).define('G', Items.GOLD_NUGGET).define('P', dev.hemicraft.redstone.RedstoneContent.CIRCUIT_PLATE)
				.pattern(" R ").pattern("GPG").pattern(" R ")
				.unlockedBy("has_circuit_plate", has(dev.hemicraft.redstone.RedstoneContent.CIRCUIT_PLATE))
				.save(output, id("pipe_gate"));
			// facades and paintbrush (ADR-0034)
			output.accept(id("facade"), new dev.hemicraft.logistics.pipe.FacadeRecipe(), null);
			shaped(RecipeCategory.TOOLS, LogisticsContent.PAINTBRUSH)
				.define('W', net.minecraft.tags.ItemTags.WOOL).define('N', Items.IRON_NUGGET).define('S', Items.STICK)
				.pattern("  W").pattern(" N ").pattern("S  ")
				.unlockedBy("has_stick", has(Items.STICK))
				.save(output, id("paintbrush"));
			for (net.minecraft.world.item.DyeColor color : net.minecraft.world.item.DyeColor.values()) {
				Item dye = BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.withDefaultNamespace(color.getName() + "_dye"));
				shapeless(RecipeCategory.TOOLS, new net.minecraft.world.item.ItemStackTemplate(LogisticsContent.PAINTBRUSH,
					net.minecraft.core.component.DataComponentPatch.builder().set(LogisticsContent.PIPE_COLOR, color).build()))
					.requires(LogisticsContent.PAINTBRUSH).requires(dye)
					.group("hemicraft:paintbrush")
					.unlockedBy("has_paintbrush", has(LogisticsContent.PAINTBRUSH))
					.save(output, id("paintbrush_" + color.getName()));
			}
			shaped(RecipeCategory.REDSTONE, dev.hemicraft.automation.AutomationContent.MOTION_FRAME, 8)
				.define('S', Items.STICK).define('N', Items.IRON_NUGGET)
				.pattern("NSN").pattern("S S").pattern("NSN")
				.unlockedBy("has_stick", has(Items.STICK))
				.save(output, id("motion_frame"));
			shaped(RecipeCategory.REDSTONE, dev.hemicraft.automation.AutomationContent.FRAME_MOTOR.block())
				.define('F', dev.hemicraft.automation.AutomationContent.MOTION_FRAME).define('P', Items.PISTON)
				.define('X', ProcessingContent.MACHINE_CASING).define('R', Items.REDSTONE)
				.pattern("FPF").pattern("RXR").pattern("FRF")
				.unlockedBy("has_machine_casing", has(ProcessingContent.MACHINE_CASING))
				.save(output, id("frame_motor"));
		}

		/**
		 * Gates: a row of circuit plates, red alloy wire and redstone torches, plus one ingredient that names the gate
		 * (ADR-0015). Lamps: glass, glowstone, dye and redstone.
		 */
		private void gatesAndLamps(ItemLike redAlloy) {
			ItemLike plate = dev.hemicraft.redstone.RedstoneContent.CIRCUIT_PLATE;
			// a stone board with copper traces (ADR-0065)
			shapeless(RecipeCategory.REDSTONE, plate, 4)
				.requires(Items.SMOOTH_STONE).requires(Items.SMOOTH_STONE).requires(ConventionalItemTags.COPPER_INGOTS)
				.unlockedBy("has_smooth_stone", has(Items.SMOOTH_STONE))
				.save(output, id("circuit_plate"));
			java.util.Map<dev.hemicraft.redstone.gate.GateKind, ItemLike> key = new java.util.EnumMap<>(dev.hemicraft.redstone.gate.GateKind.class);
			key.put(dev.hemicraft.redstone.gate.GateKind.OR, Items.REDSTONE);
			key.put(dev.hemicraft.redstone.gate.GateKind.NOR, Items.QUARTZ);
			key.put(dev.hemicraft.redstone.gate.GateKind.NOT, Items.IRON_NUGGET);
			key.put(dev.hemicraft.redstone.gate.GateKind.AND, Items.GOLD_NUGGET);
			key.put(dev.hemicraft.redstone.gate.GateKind.NAND, Items.COPPER_INGOT);
			key.put(dev.hemicraft.redstone.gate.GateKind.XOR, Items.LAPIS_LAZULI);
			key.put(dev.hemicraft.redstone.gate.GateKind.XNOR, Items.AMETHYST_SHARD);
			key.put(dev.hemicraft.redstone.gate.GateKind.BUFFER, Items.GLOWSTONE_DUST);
			key.put(dev.hemicraft.redstone.gate.GateKind.MULTIPLEXER, Items.STRING);
			key.put(dev.hemicraft.redstone.gate.GateKind.PULSE, Items.STONE_BUTTON);
			key.put(dev.hemicraft.redstone.gate.GateKind.REPEATER, Items.REPEATER);
			key.put(dev.hemicraft.redstone.gate.GateKind.RANDOMIZER, Materials.ENERGIZED_SILICON);
			key.put(dev.hemicraft.redstone.gate.GateKind.RS_LATCH, Items.LEVER);
			key.put(dev.hemicraft.redstone.gate.GateKind.TOGGLE_LATCH, Items.STONE_PRESSURE_PLATE);
			key.put(dev.hemicraft.redstone.gate.GateKind.TRANSPARENT_LATCH, Items.GLASS_PANE);
			key.put(dev.hemicraft.redstone.gate.GateKind.LIGHT_SENSOR, Items.DAYLIGHT_DETECTOR);
			key.put(dev.hemicraft.redstone.gate.GateKind.RAIN_SENSOR, Items.BUCKET);
			key.put(dev.hemicraft.redstone.gate.GateKind.TIMER, Items.CLOCK);
			key.put(dev.hemicraft.redstone.gate.GateKind.SEQUENCER, Items.COMPASS);
			key.put(dev.hemicraft.redstone.gate.GateKind.COUNTER, Items.PAPER);
			key.put(dev.hemicraft.redstone.gate.GateKind.STATE_CELL, Materials.INFUSED_SILICON);
			key.put(dev.hemicraft.redstone.gate.GateKind.SYNCHRONIZER, Items.SLIME_BALL);
			key.put(dev.hemicraft.redstone.gate.GateKind.COMPARATOR, Items.COMPARATOR);
			for (dev.hemicraft.redstone.gate.GateKind kind : dev.hemicraft.redstone.gate.GateKind.values()) {
				ItemLike gate = dev.hemicraft.redstone.RedstoneContent.GATES.get(kind).item();
				shaped(RecipeCategory.REDSTONE, gate)
					.define('X', key.get(kind)).define('T', Items.REDSTONE_TORCH).define('W', redAlloy).define('P', plate)
					.pattern("TXT").pattern("WWW").pattern("PPP")
					.unlockedBy("has_circuit_plate", has(plate))
					.save(output, id(kind.id() + "_gate"));
			}
			shaped(RecipeCategory.TOOLS, dev.hemicraft.redstone.RedstoneContent.MULTIMETER)
				.define('W', redAlloy).define('G', Items.GLASS_PANE).define('C', Items.COMPARATOR).define('P', plate)
				.pattern("WGW").pattern("PCP").pattern("PPP")
				.unlockedBy("has_red_alloy_wire", has(redAlloy))
				.save(output, id("multimeter"));
			for (net.minecraft.world.item.DyeColor color : net.minecraft.world.item.DyeColor.values()) {
				ItemLike lamp = dev.hemicraft.redstone.RedstoneContent.LAMPS.get(color);
				shaped(RecipeCategory.REDSTONE, lamp)
					.define('G', Items.GLASS_PANE).define('L', Items.GLOWSTONE_DUST).define('D', vanillaItem(color.getName() + "_dye"))
					.define('R', Items.REDSTONE)
					.pattern("GDG").pattern("GLG").pattern("GRG")
					.unlockedBy("has_glowstone_dust", has(Items.GLOWSTONE_DUST))
					.save(output, id(color.getName() + "_lamp"));
				for (dev.hemicraft.redstone.lamp.LightFixtureBlock.Kind kind : dev.hemicraft.redstone.lamp.LightFixtureBlock.Kind.values()) {
					ItemLike frame = kind == dev.hemicraft.redstone.lamp.LightFixtureBlock.Kind.FIXTURE ? Items.SMOOTH_STONE_SLAB : Items.IRON_BARS;
					// inverted lamps and fixtures are no longer made (ADR-0067)
					ItemLike result = dev.hemicraft.redstone.RedstoneContent.FIXTURES.get(kind).get(color);
					shapeless(RecipeCategory.REDSTONE, result, 2)
						.requires(lamp).requires(frame)
						.unlockedBy("has_lamp", has(lamp))
						.save(output, id(color.getName() + "_" + kind.id()));
				}
			}
			shaped(RecipeCategory.REDSTONE, dev.hemicraft.redstone.RedstoneContent.PROJECT_BENCH)
				.define('S', Items.SMOOTH_STONE).define('T', Items.CRAFTING_TABLE).define('C', Items.CHEST).define('P', ItemTags.PLANKS)
				.pattern("SSS").pattern("PTP").pattern("PCP")
				.unlockedBy("has_crafting_table", has(Items.CRAFTING_TABLE))
				.save(output, id("project_bench"));
			shaped(RecipeCategory.REDSTONE, dev.hemicraft.redstone.RedstoneContent.SEGMENT_DISPLAY)
				.define('S', Items.SMOOTH_STONE).define('G', Items.GLASS_PANE).define('R', Items.REDSTONE)
				.define('L', dev.hemicraft.redstone.RedstoneContent.LAMPS.get(net.minecraft.world.item.DyeColor.RED))
				.pattern("SGS").pattern("RLR").pattern("SSS")
				.unlockedBy("has_lamp", has(dev.hemicraft.redstone.RedstoneContent.LAMPS.get(net.minecraft.world.item.DyeColor.RED)))
				.save(output, id("segment_display"));
		}

		private static ItemLike vanillaItem(String name) {
			return net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.withDefaultNamespace(name));
		}

		/** Material, glass, material in a row make eight pipes (as in BuildCraft). */
		private void pipe(PipeType type, ItemLike material) {
			pipe(shaped(RecipeCategory.TRANSPORTATION, LogisticsContent.ITEM_PIPES.get(type), 8).define('M', material), type);
		}

		private void pipe(PipeType type, TagKey<Item> material) {
			pipe(shaped(RecipeCategory.TRANSPORTATION, LogisticsContent.ITEM_PIPES.get(type), 8).define('M', material), type);
		}

		private void pipe(net.minecraft.data.recipes.ShapedRecipeBuilder builder, PipeType type) {
			builder.define('G', Items.GLASS).pattern("MGM").unlockedBy("has_glass", has(Items.GLASS)).save(output, id(type.id()));
		}

		/** Three ingots in a row make six bare cables. */
		private void bareCable(CableType type, TagKey<Item> ingot) {
			shaped(RecipeCategory.REDSTONE, cable(type), 6)
				.define('I', ingot)
				.pattern("III")
				.unlockedBy("has_ingot", has(ingot))
				.save(output, id(type.id()));
		}

		private void insulate(CableType bare, CableType insulated) {
			shapeless(RecipeCategory.REDSTONE, cable(insulated))
				.requires(cable(bare)).requires(HCTags.RUBBER)
				.unlockedBy("has_cable", has(cable(bare)))
				.save(output, id(insulated.id()));
		}

		/** Each transformer wraps the previous one with the next tier's cable and a component. */
		private void transformer(ItemLike result, ItemLike cable, ItemLike previous, Ingredient component) {
			shaped(RecipeCategory.REDSTONE, result)
				.define('C', cable).define('M', previous).define('B', component)
				.pattern(" C ").pattern("BMB").pattern(" C ")
				.unlockedBy("has_previous_transformer", has(previous))
				.save(output, id(name(result)));
		}

		private void smeltAndBlast(ItemLike input, ItemLike result, float xp) {
			SimpleCookingRecipeBuilder.smelting(Ingredient.of(input), RecipeCategory.MISC, CookingBookCategory.MISC, result, xp, SMELT_TIME)
				.unlockedBy(getHasName(input), has(input))
				.save(output, id(name(result) + "_from_smelting_" + name(input)));
			SimpleCookingRecipeBuilder.blasting(Ingredient.of(input), RecipeCategory.MISC, CookingBookCategory.MISC, result, xp, BLAST_TIME)
				.unlockedBy(getHasName(input), has(input))
				.save(output, id(name(result) + "_from_blasting_" + name(input)));
		}
	}
}

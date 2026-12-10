package dev.hemicraft.datagen;

import dev.hemicraft.core.item.WrenchItem;
import dev.hemicraft.core.registry.Reg;
import dev.hemicraft.logistics.fluid.FluidDeviceBlock;
import dev.hemicraft.logistics.pipe.AbstractPipeBlock;
import dev.hemicraft.logistics.pipe.PipeType;
import dev.hemicraft.machine.DirectionalMachineBlock;
import dev.hemicraft.machine.HorizontalMachineBlock;
import dev.hemicraft.machine.MachineBlock;
import dev.hemicraft.processing.ProcessingContent;
import dev.hemicraft.materials.GemSet;
import dev.hemicraft.materials.Materials;
import dev.hemicraft.materials.RubberWood;
import dev.hemicraft.materials.MetalSet;
import dev.hemicraft.materials.HCTags;
import dev.hemicraft.worldgen.RuinKind;
import dev.hemicraft.worldgen.HCFeatures;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricTagsProvider;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBiomeTags;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalItemTags;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockItemTags;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.PoiTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/** Block, item and biome tags. */
public final class HCTagProviders {
	private HCTagProviders() {
	}

	static ResourceKey<Block> key(Block block) {
		return BuiltInRegistries.BLOCK.getResourceKey(block).orElseThrow();
	}

	static ResourceKey<Item> key(Item item) {
		return BuiltInRegistries.ITEM.getResourceKey(item).orElseThrow();
	}

	/** One ore family (stone + deepslate variant) with its tag name and harvest level. */
	record Ore(String material, Block stone, Block deepslate, boolean needsIron) {
	}

	static List<Ore> ores() {
		List<Ore> ores = new ArrayList<>();
		for (MetalSet set : MetalSet.all()) {
			if (set.ore != null) {
				ores.add(new Ore(set.id, set.ore, set.deepslateOre, set == Materials.URANIUM));
			}
		}
		for (GemSet set : GemSet.all()) {
			ores.add(new Ore(set.id, set.ore, set.deepslateOre, true));
		}
		ores.add(new Ore("electrotine", Materials.ELECTROTINE_ORE, Materials.DEEPSLATE_ELECTROTINE_ORE, true));
		return ores;
	}

	/** Storage blocks keyed by their {@code c:storage_blocks/<name>} suffix. */
	record Storage(String name, Block block, boolean needsIron) {
	}

	static List<Storage> storageBlocks() {
		List<Storage> list = new ArrayList<>();
		for (MetalSet set : MetalSet.all()) {
			if (set.storageBlock != null) {
				list.add(new Storage(set.id, set.storageBlock, false));
			}
			if (set.rawBlock != null) {
				list.add(new Storage("raw_" + set.id, set.rawBlock, false));
			}
		}
		for (GemSet set : GemSet.all()) {
			list.add(new Storage(set.id, set.storageBlock, true));
		}
		list.add(new Storage("electrotine", Materials.ELECTROTINE_BLOCK, false));
		return list;
	}

	/** A material item, its specific tag ({@code c:ingots/tin}) and the general tag that includes it ({@code c:ingots}). */
	record MaterialTag(Item item, TagKey<Item> specific, TagKey<Item> general) {
	}

	static List<MaterialTag> materialTags() {
		List<MaterialTag> list = new ArrayList<>();
		for (MetalSet set : MetalSet.all()) {
			if (!set.vanilla) {
				add(list, set.ingot, HCTags.ingots(set.id), ConventionalItemTags.INGOTS);
				add(list, set.nugget, HCTags.nuggets(set.id), ConventionalItemTags.NUGGETS);
				add(list, set.raw, HCTags.rawMaterials(set.id), ConventionalItemTags.RAW_MATERIALS);
			}
			add(list, set.dust, HCTags.dusts(set.id), ConventionalItemTags.DUSTS);
			add(list, set.plate, HCTags.plates(set.id), HCTags.commonItem("plates"));
			add(list, set.gear, HCTags.gears(set.id), HCTags.commonItem("gears"));
		}
		for (GemSet set : GemSet.all()) {
			add(list, set.gem, HCTags.gems(set.id), ConventionalItemTags.GEMS);
		}
		add(list, Materials.COAL_DUST, HCTags.dusts("coal"), ConventionalItemTags.DUSTS);
		add(list, Materials.DIAMOND_DUST, HCTags.dusts("diamond"), ConventionalItemTags.DUSTS);
		add(list, Materials.SULFUR_DUST, HCTags.dusts("sulfur"), ConventionalItemTags.DUSTS);
		add(list, Materials.OBSIDIAN_DUST, HCTags.dusts("obsidian"), ConventionalItemTags.DUSTS);
		add(list, Materials.LAPIS_DUST, HCTags.dusts("lapis"), ConventionalItemTags.DUSTS);
		add(list, Materials.ELECTROTINE_DUST, HCTags.dusts("electrotine"), ConventionalItemTags.DUSTS);
		add(list, Materials.ELECTROTINE_INGOT, HCTags.ingots("electrotine_alloy"), ConventionalItemTags.INGOTS);
		add(list, Materials.RED_ALLOY_INGOT, HCTags.ingots("red_alloy"), ConventionalItemTags.INGOTS);
		add(list, Materials.WOODEN_GEAR, HCTags.gears("wooden"), HCTags.commonItem("gears"));
		add(list, Materials.STONE_GEAR, HCTags.gears("stone"), HCTags.commonItem("gears"));
		add(list, Materials.DIAMOND_GEAR, HCTags.gears("diamond"), HCTags.commonItem("gears"));
		return list;
	}

	private static void add(List<MaterialTag> list, Item item, TagKey<Item> specific, TagKey<Item> general) {
		if (item != null) {
			list.add(new MaterialTag(item, specific, general));
		}
	}

	/** Every item tag this mod defines (used for tag translations shown by recipe viewers). */
	static Set<TagKey<Item>> itemTagIds() {
		Set<TagKey<Item>> tags = new LinkedHashSet<>();
		ores().forEach(ore -> tags.add(HCTags.oreItems(ore.material())));
		storageBlocks().forEach(storage -> tags.add(HCTags.storageBlockItems(storage.name())));
		for (MaterialTag tag : materialTags()) {
			tags.add(tag.specific());
			tags.add(tag.general());
		}
		tags.add(ConventionalItemTags.ORES);
		tags.add(ConventionalItemTags.STORAGE_BLOCKS);
		tags.add(HCTags.SILICON);
		tags.add(HCTags.CRYSTAL_GEMS);
		tags.add(HCTags.RUBBER);
		tags.add(HCTags.RUBBER_LOGS);
		return tags;
	}

	public static final class BlockTagProvider extends FabricTagsProvider.BlockTagsProvider {
		public BlockTagProvider(FabricPackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
			super(output, registries);
		}

		@Override
		protected void addTags(HolderLookup.Provider registries) {
			for (Ore ore : ores()) {
				builder(HCTags.ores(ore.material())).add(key(ore.stone()), key(ore.deepslate()));
				builder(ConventionalBlockTags.ORES).addTag(HCTags.ores(ore.material()));
				builder(ConventionalBlockTags.ORES_IN_GROUND_STONE).add(key(ore.stone()));
				builder(ConventionalBlockTags.ORES_IN_GROUND_DEEPSLATE).add(key(ore.deepslate()));
				builder(BlockTags.MINEABLE_WITH_PICKAXE).add(key(ore.stone()), key(ore.deepslate()));
				builder(ore.needsIron() ? BlockTags.NEEDS_IRON_TOOL : BlockTags.NEEDS_STONE_TOOL).add(key(ore.stone()), key(ore.deepslate()));
			}
			for (dev.hemicraft.materials.BasaltOres.Ore ore : dev.hemicraft.materials.BasaltOres.all()) {
				builder(HCTags.ores(ore.material())).add(key(ore.block()));
				builder(ConventionalBlockTags.ORES).add(key(ore.block()));
				builder(BlockTags.MINEABLE_WITH_PICKAXE).add(key(ore.block()));
				builder(BlockTags.NEEDS_IRON_TOOL).add(key(ore.block()));
			}
			for (Storage storage : storageBlocks()) {
				builder(HCTags.storageBlocks(storage.name())).add(key(storage.block()));
				builder(ConventionalBlockTags.STORAGE_BLOCKS).addTag(HCTags.storageBlocks(storage.name()));
				builder(BlockTags.MINEABLE_WITH_PICKAXE).add(key(storage.block()));
				builder(storage.needsIron() ? BlockTags.NEEDS_IRON_TOOL : BlockTags.NEEDS_STONE_TOOL).add(key(storage.block()));
			}

			builder(HCTags.RUBBER_LOGS_BLOCK).add(key(Materials.RUBBER_LOG), key(Materials.RUBBER_WOOD),
				key(RubberWood.STRIPPED_LOG), key(RubberWood.STRIPPED_WOOD));
			builder(BlockItemTags.LOGS_THAT_BURN).addTag(HCTags.RUBBER_LOGS_BLOCK);
			builder(BlockItemTags.PLANKS).add(key(Materials.RUBBER_PLANKS));
			builder(BlockItemTags.WOODEN_STAIRS).add(key(Materials.RUBBER_STAIRS));
			builder(BlockItemTags.WOODEN_SLABS).add(key(Materials.RUBBER_SLAB));
			builder(BlockItemTags.LEAVES).add(key(Materials.RUBBER_LEAVES));
			builder(BlockItemTags.SAPLINGS).add(key(Materials.RUBBER_SAPLING));
			builder(BlockTags.MINEABLE_WITH_AXE).add(key(Materials.RUBBER_LOG), key(Materials.RUBBER_WOOD), key(Materials.RUBBER_PLANKS),
				key(Materials.RUBBER_STAIRS), key(Materials.RUBBER_SLAB));
			builder(BlockItemTags.WOODEN_FENCES).add(key(RubberWood.FENCE));
			builder(BlockItemTags.FENCE_GATES).add(key(RubberWood.FENCE_GATE));
			builder(BlockItemTags.WOODEN_DOORS).add(key(RubberWood.DOOR));
			builder(BlockItemTags.WOODEN_TRAPDOORS).add(key(RubberWood.TRAPDOOR));
			builder(BlockItemTags.WOODEN_BUTTONS).add(key(RubberWood.BUTTON));
			builder(BlockItemTags.WOODEN_PRESSURE_PLATES).add(key(RubberWood.PRESSURE_PLATE));
			builder(BlockItemTags.WOODEN_SHELVES).add(key(RubberWood.SHELF));
			builder(BlockTags.FLOWER_POTS).add(key(RubberWood.POTTED_SAPLING));
			builder(BlockTags.MINEABLE_WITH_HOE).add(key(Materials.RUBBER_LEAVES));

			builder(BlockTags.MINEABLE_WITH_PICKAXE).add(key(Materials.MARBLE), key(Materials.MARBLE_STAIRS), key(Materials.MARBLE_SLAB),
				key(Materials.MARBLE_WALL), key(Materials.MARBLE_BRICKS), key(Materials.MARBLE_BRICK_STAIRS), key(Materials.MARBLE_BRICK_SLAB),
				key(Materials.MARBLE_BRICK_WALL));
			builder(BlockItemTags.STAIRS).add(key(Materials.MARBLE_STAIRS), key(Materials.MARBLE_BRICK_STAIRS));
			builder(BlockItemTags.SLABS).add(key(Materials.MARBLE_SLAB), key(Materials.MARBLE_BRICK_SLAB));
			builder(BlockItemTags.WALLS).add(key(Materials.MARBLE_WALL), key(Materials.MARBLE_BRICK_WALL));
			builder(ConventionalBlockTags.STONES).add(key(Materials.MARBLE), key(Materials.BASALT));
			for (Materials.StoneSet set : Materials.blockSets()) {
				builder(BlockTags.MINEABLE_WITH_PICKAXE).add(key(set.base), key(set.stairs), key(set.slab), key(set.wall));
				builder(BlockItemTags.STAIRS).add(key(set.stairs));
				builder(BlockItemTags.SLABS).add(key(set.slab));
				builder(BlockItemTags.WALLS).add(key(set.wall));
			}

			builder(BlockTags.MINEABLE_WITH_AXE).add(key(dev.hemicraft.logistics.LogisticsContent.BULK_CRATE));
			builder(BlockTags.MINEABLE_WITH_PICKAXE).add(key(dev.hemicraft.processing.plant.PlantContent.PORT));
			builder(HCTags.SHOWN_ON_MAP).add(key(dev.hemicraft.processing.plant.PlantContent.PLANT.block()), key(dev.hemicraft.logistics.LogisticsContent.QUARRY.block()),
				key(dev.hemicraft.logistics.LogisticsContent.FILLER.block()), key(dev.hemicraft.nuclear.NuclearContent.NUCLEAR_REACTOR.block()),
				key(dev.hemicraft.matter.MatterContent.MASS_FABRICATOR.block()), key(dev.hemicraft.teleport.TeleportContent.TELEPORTER));
			builder(WrenchItem.ROTATABLE).add(key(Blocks.OBSERVER), key(Blocks.DISPENSER),
				key(Blocks.DROPPER), key(Blocks.FURNACE),
				key(Blocks.BLAST_FURNACE), key(Blocks.SMOKER), key(Blocks.BARREL), key(Blocks.HOPPER), key(Blocks.CRAFTER),
				key(Blocks.STONECUTTER), key(Blocks.LOOM), key(Blocks.CHISELED_BOOKSHELF), key(Blocks.CARVED_PUMPKIN), key(Blocks.JACK_O_LANTERN),
				key(Blocks.END_ROD));

			builder(BlockTags.MINEABLE_WITH_PICKAXE).add(key(dev.hemicraft.worldgen.RuinContent.DERELICT_MACHINE),
				key(dev.hemicraft.energy.EnergyContent.ENERGY_MONITOR), key(dev.hemicraft.logistics.terminal.TerminalContent.TERMINAL));
			builder(HCTags.TERMINAL_STORAGE).add(key(dev.hemicraft.logistics.LogisticsContent.BULK_CRATE)).addOptionalTag(ConventionalBlockTags.CHESTS)
				.addOptionalTag(ConventionalBlockTags.BARRELS).addOptionalTag(BlockTags.SHULKER_BOXES);
			builder(BlockTags.MINEABLE_WITH_PICKAXE).add(key(dev.hemicraft.energy.EnergyContent.DETECTOR_CABLE),
				key(dev.hemicraft.energy.EnergyContent.SPLITTER_CABLE), key(dev.hemicraft.energy.EnergyContent.CHARGE_PAD),
				key(Materials.REINFORCED_STONE), key(Materials.REINFORCED_GLASS));
			builder(BlockTags.NEEDS_IRON_TOOL).add(key(Materials.REINFORCED_STONE), key(Materials.REINFORCED_GLASS));
			builder(BlockTags.MINEABLE_WITH_PICKAXE).add(key(ProcessingContent.MACHINE_CASING), key(ProcessingContent.ADVANCED_MACHINE_CASING),
				key(dev.hemicraft.nuclear.NuclearContent.REACTOR_CHAMBER), key(dev.hemicraft.teleport.TeleportContent.TELEPORTER));
			for (Block block : Reg.blocks().keySet()) {
				if (block instanceof MachineBlock) {
					builder(BlockTags.MINEABLE_WITH_PICKAXE).add(key(block));
				}
				if (block instanceof dev.hemicraft.automation.ActuatorBlock) {
					builder(BlockTags.MINEABLE_WITH_PICKAXE).add(key(block));
					builder(WrenchItem.ROTATABLE).add(key(block));
				}
				if (block instanceof dev.hemicraft.automation.MotionFrameBlock) {
					builder(BlockTags.MINEABLE_WITH_AXE).add(key(block));
				}
				if (block instanceof FluidDeviceBlock) {
					builder(BlockTags.MINEABLE_WITH_PICKAXE).add(key(block));
				}
				if (block instanceof AbstractPipeBlock pipe) {
					builder(pipe.type() == PipeType.WOODEN ? BlockTags.MINEABLE_WITH_AXE : BlockTags.MINEABLE_WITH_PICKAXE).add(key(block));
				}
				if (block instanceof HorizontalMachineBlock || block instanceof DirectionalMachineBlock) {
					builder(WrenchItem.ROTATABLE).add(key(block));
				}
			}
		}
	}

	public static final class ItemTagProvider extends FabricTagsProvider.ItemTagsProvider {
		public ItemTagProvider(FabricPackOutput output, CompletableFuture<HolderLookup.Provider> registries, BlockTagProvider blockTags) {
			super(output, registries, blockTags);
		}

		@Override
		protected void addTags(HolderLookup.Provider registries) {
			builder(HCTags.CRYSTAL_GEMS).addOptionalTag(ConventionalItemTags.DIAMOND_GEMS);
			for (String gem : List.of("ruby", "sapphire", "peridot")) {
				builder(HCTags.CRYSTAL_GEMS).addOptionalTag(HCTags.gems(gem));
			}
			for (Ore ore : ores()) {
				copy(HCTags.ores(ore.material()), HCTags.oreItems(ore.material()));
				builder(ConventionalItemTags.ORES).addTag(HCTags.oreItems(ore.material()));
			}
			for (Storage storage : storageBlocks()) {
				copy(HCTags.storageBlocks(storage.name()), HCTags.storageBlockItems(storage.name()));
				builder(ConventionalItemTags.STORAGE_BLOCKS).addTag(HCTags.storageBlockItems(storage.name()));
			}
			copy(ConventionalBlockTags.ORES_IN_GROUND_STONE, HCTags.commonItem("ores_in_ground/stone"));
			copy(ConventionalBlockTags.ORES_IN_GROUND_DEEPSLATE, HCTags.commonItem("ores_in_ground/deepslate"));

			for (MaterialTag tag : materialTags()) {
				builder(tag.specific()).add(key(tag.item()));
				builder(tag.general()).addTag(tag.specific());
			}
			builder(HCTags.SILICON).add(key(Materials.SILICON));
			builder(HCTags.RUBBER).add(key(Materials.RUBBER));
			builder(ItemTags.STONE_CRAFTING_MATERIALS).add(key(Materials.BASALT_COBBLE.asItem()));
			builder(ItemTags.STONE_TOOL_MATERIALS).add(key(Materials.BASALT_COBBLE.asItem()));
			// IC2's default recycler blacklist: cheap items that would otherwise be scrap farms.
			builder(ProcessingContent.RECYCLER_BLACKLIST).add(key(Items.STICK), key(Items.SNOWBALL), key(Items.SNOW_BLOCK),
				key(Items.GLASS_PANE), key(Items.SCAFFOLDING));
			builder(ProcessingContent.CANNING_BLACKLIST).add(key(Items.SPIDER_EYE), key(Items.POISONOUS_POTATO), key(Items.PUFFERFISH),
				key(Items.CHORUS_FRUIT), key(Items.GOLDEN_APPLE), key(Items.ENCHANTED_GOLDEN_APPLE), key(Items.GOLDEN_CARROT));

			copy(HCTags.RUBBER_LOGS_BLOCK, HCTags.RUBBER_LOGS);
			copy(BlockItemTags.LOGS_THAT_BURN);
			copy(BlockItemTags.PLANKS);
			copy(BlockItemTags.WOODEN_STAIRS);
			copy(BlockItemTags.WOODEN_SLABS);
			copy(BlockItemTags.LEAVES);
			copy(BlockItemTags.SAPLINGS);
			copy(BlockItemTags.WOODEN_FENCES);
			copy(BlockItemTags.FENCE_GATES);
			copy(BlockItemTags.WOODEN_DOORS);
			copy(BlockItemTags.WOODEN_TRAPDOORS);
			copy(BlockItemTags.WOODEN_BUTTONS);
			copy(BlockItemTags.WOODEN_PRESSURE_PLATES);
			copy(BlockItemTags.WOODEN_SHELVES);
			copy(BlockItemTags.STAIRS);
			copy(BlockItemTags.SLABS);
			copy(BlockItemTags.WALLS);
			copy(ConventionalBlockTags.STONES, HCTags.commonItem("stones"));
		}
	}

	public static final class BiomeTagProvider extends FabricTagsProvider<Biome> {
		public BiomeTagProvider(FabricPackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
			super(output, Registries.BIOME, registries);
		}

		@Override
		protected void addTags(HolderLookup.Provider registries) {
			for (TagKey<Biome> tag : List.of(BiomeTags.IS_OVERWORLD, BiomeTags.IS_SAVANNA, ConventionalBiomeTags.IS_OVERWORLD, ConventionalBiomeTags.IS_SAVANNA,
					ConventionalBiomeTags.IS_WASTELAND)) {
				builder(tag).add(HCFeatures.OIL_BARRENS);
			}
			builder(HCFeatures.HAS_VOLCANO).addOptionalTag(ConventionalBiomeTags.IS_OVERWORLD);
			builder(RuinKind.FACTORY.biomes()).addOptionalTag(ConventionalBiomeTags.IS_PLAINS).addOptionalTag(ConventionalBiomeTags.IS_FOREST)
				.addOptionalTag(ConventionalBiomeTags.IS_TAIGA).addOptionalTag(ConventionalBiomeTags.IS_SAVANNA);
			builder(RuinKind.OIL_RIG.biomes()).addOptionalTag(ConventionalBiomeTags.IS_DESERT).addOptionalTag(ConventionalBiomeTags.IS_BADLANDS)
				.addOptionalTag(ConventionalBiomeTags.IS_SAVANNA);
			builder(RuinKind.WIND_STATION.biomes()).addOptionalTag(ConventionalBiomeTags.IS_PLAINS).addOptionalTag(ConventionalBiomeTags.IS_HILL)
				.addOptionalTag(ConventionalBiomeTags.IS_WINDSWEPT);
			builder(RuinKind.BUNKER.biomes()).addOptionalTag(ConventionalBiomeTags.IS_PLAINS).addOptionalTag(ConventionalBiomeTags.IS_FOREST)
				.addOptionalTag(ConventionalBiomeTags.IS_TAIGA).addOptionalTag(ConventionalBiomeTags.IS_DESERT)
				.addOptionalTag(ConventionalBiomeTags.IS_SNOWY_PLAINS);
			builder(RuinKind.LOST_TOWN.biomes()).addOptionalTag(ConventionalBiomeTags.IS_PLAINS).addOptionalTag(ConventionalBiomeTags.IS_SAVANNA)
				.addOptionalTag(ConventionalBiomeTags.IS_FOREST).addOptionalTag(ConventionalBiomeTags.IS_TAIGA);
			// rubber trees want warmth and rain: common in jungles and swamps, rare in temperate forests, never in the cold
			builder(HCFeatures.HAS_RUBBER_TREE_COMMON).addOptionalTag(ConventionalBiomeTags.IS_SWAMP).addOptionalTag(ConventionalBiomeTags.IS_JUNGLE);
			builder(HCFeatures.HAS_RUBBER_TREE_RARE).add(net.minecraft.world.level.biome.Biomes.FOREST, net.minecraft.world.level.biome.Biomes.FLOWER_FOREST,
				net.minecraft.world.level.biome.Biomes.DARK_FOREST, net.minecraft.world.level.biome.Biomes.BIRCH_FOREST,
				net.minecraft.world.level.biome.Biomes.OLD_GROWTH_BIRCH_FOREST);
		}
	}

	public static final class PoiTagProvider extends FabricTagsProvider<PoiType> {
		public PoiTagProvider(FabricPackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
			super(output, Registries.POINT_OF_INTEREST_TYPE, registries);
		}

		@Override
		protected void addTags(HolderLookup.Provider registries) {
			builder(PoiTypeTags.ACQUIRABLE_JOB_SITE).add(dev.hemicraft.village.Engineer.JOB_SITE);
		}
	}
}

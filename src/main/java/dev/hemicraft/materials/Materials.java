package dev.hemicraft.materials;

import java.util.function.BiFunction;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProvider;
import net.minecraft.resources.ResourceKey;
import dev.hemicraft.core.registry.Reg;
import dev.hemicraft.core.registry.Tab;
import dev.hemicraft.worldgen.HCFeatures;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.random.WeightedList;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.UntintedParticleLeavesBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.sounds.AmbientLeavesBlockSoundPlayer;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;

/** Unified materials (docs/design/content-list.md, "Materials"). */
public final class Materials {
	// --- Reinforced blocks (ADR-0069): as blast resistant as obsidian, harder to break ---
	public static final Block REINFORCED_STONE = Reg.block("reinforced_stone", Block::new,
		BlockBehaviour.Properties.of().mapColor(MapColor.STONE).requiresCorrectToolForDrops().strength(30.0F, 1200.0F),
		"Reinforced Stone", Reg.BlockModel.CUBE, Tab.MATERIALS);
	public static final Block REINFORCED_GLASS = Reg.block("reinforced_glass", net.minecraft.world.level.block.TransparentBlock::new,
		BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.GLASS).requiresCorrectToolForDrops().strength(10.0F, 1200.0F),
		"Reinforced Glass", Reg.BlockModel.CUBE, Tab.MATERIALS);

	// --- Metals -------------------------------------------------------------------------------------------------
	public static final MetalSet TIN = MetalSet.builder("tin", "Tin")
		.ore().ingotSet().dust().plate().gear().build();
	public static final MetalSet SILVER = MetalSet.builder("silver", "Silver")
		.ore().ingotSet().dust().plate().build();
	public static final MetalSet LEAD = MetalSet.builder("lead", "Lead")
		.ore().ingotSet().dust().plate().build();
	public static final MetalSet URANIUM = MetalSet.builder("uranium", "Uranium")
		.ore().ingotSet().dust().build();
	public static final MetalSet BRONZE = MetalSet.builder("bronze", "Bronze")
		.ingotSet().dust().plate().gear().build();
	public static final MetalSet REFINED_IRON = MetalSet.builder("refined_iron", "Refined Iron")
		.ingot().storageBlock().plate().build();
	public static final MetalSet COPPER = MetalSet.builder("copper", "Copper").vanilla().dust().plate().build();
	public static final MetalSet IRON = MetalSet.builder("iron", "Iron").vanilla().dust().plate().gear().build();
	public static final MetalSet GOLD = MetalSet.builder("gold", "Gold").vanilla().dust().plate().gear().build();

	// --- Simple dusts -------------------------------------------------------------------------------------------
	public static final Item COAL_DUST = flat("coal_dust", "Coal Dust");
	public static final Item DIAMOND_DUST = flat("diamond_dust", "Diamond Dust");
	public static final Item SULFUR_DUST = flat("sulfur_dust", "Sulfur Dust");
	public static final Item OBSIDIAN_DUST = flat("obsidian_dust", "Obsidian Dust");
	public static final Item LAPIS_DUST = flat("lapis_dust", "Lapis Lazuli Dust");

	// --- Gears (BuildCraft) -------------------------------------------------------------------------------------
	public static final Item WOODEN_GEAR = flat("wooden_gear", "Wooden Gear");
	public static final Item STONE_GEAR = flat("stone_gear", "Stone Gear");
	public static final Item DIAMOND_GEAR = flat("diamond_gear", "Diamond Gear");

	// --- Gems (Project Red) -------------------------------------------------------------------------------------
	public static final GemSet RUBY = new GemSet("ruby", "Ruby");
	public static final GemSet SAPPHIRE = new GemSet("sapphire", "Sapphire");
	public static final GemSet PERIDOT = new GemSet("peridot", "Peridot");

	// --- Electrotine, red alloy, silicon (Project Red) ----------------------------------------------------------
	public static final Block ELECTROTINE_ORE = Reg.block("electrotine_ore", p -> new DropExperienceBlock(UniformInt.of(1, 5), p),
		MetalSet.oreProperties(), "Electrotine Ore", Reg.BlockModel.CUSTOM, Tab.MATERIALS);
	public static final Block DEEPSLATE_ELECTROTINE_ORE = Reg.block("deepslate_electrotine_ore",
		p -> new DropExperienceBlock(UniformInt.of(1, 5), p), MetalSet.deepslateOreProperties(),
		"Deepslate Electrotine Ore", Reg.BlockModel.CUSTOM, Tab.MATERIALS);
	public static final Item ELECTROTINE_DUST = flat("electrotine_dust", "Electrotine Dust");
	public static final Item ELECTROTINE_INGOT = flat("electrotine_ingot", "Electrotine Alloy Ingot");
	public static final Block ELECTROTINE_BLOCK = Reg.block("electrotine_block", Block::new,
		MetalSet.storageProperties(MapColor.COLOR_LIGHT_BLUE), "Block of Electrotine",
		Reg.BlockModel.CUBE, Tab.MATERIALS);
	public static final Item ELECTROTINE_ALLOY_COMPOUND = flat("electrotine_alloy_compound", "Electrotine Alloy Compound");
	public static final Item RED_ALLOY_COMPOUND = flat("red_alloy_compound", "Red Alloy Compound");
	public static final Item RED_ALLOY_INGOT = flat("red_alloy_ingot", "Red Alloy Ingot");
	public static final Item SILICON_COMPOUND = flat("silicon_compound", "Sand Coal Compound");
	public static final Item SILICON_BOULE = flat("silicon_boule", "Silicon Boule");
	public static final Item SILICON = flat("silicon", "Silicon");
	public static final Item INFUSED_SILICON_COMPOUND = flat("infused_silicon_compound", "Red Silicon Compound");
	public static final Item INFUSED_SILICON = flat("infused_silicon", "Infused Silicon");
	public static final Item ENERGIZED_SILICON_COMPOUND = flat("energized_silicon_compound", "Glowing Silicon Compound");
	public static final Item ENERGIZED_SILICON = flat("energized_silicon", "Energized Silicon");

	// --- Rubber (IC2) -------------------------------------------------------------------------------------------
	public static final Block RUBBER_LOG = Reg.block("rubber_log", RubberLogBlock::new,
		Blocks.logProperties(MapColor.TERRACOTTA_BROWN, MapColor.COLOR_BROWN, SoundType.WOOD),
		"Rubber Log", Reg.BlockModel.CUSTOM, Tab.MATERIALS,
		fuelItem(ContextIntProviders.COOKING_TIME_WOOD_BLOCKS));
	public static final Block RUBBER_WOOD = Reg.block("rubber_wood", RotatedPillarBlock::new,
		Blocks.logProperties(MapColor.COLOR_BROWN, MapColor.COLOR_BROWN, SoundType.WOOD),
		"Rubber Wood", Reg.BlockModel.CUSTOM, Tab.MATERIALS,
		fuelItem(ContextIntProviders.COOKING_TIME_WOOD_BLOCKS));
	public static final Block RUBBER_PLANKS = Reg.block("rubber_planks", Block::new,
		BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).instrument(NoteBlockInstrument.BASS).strength(2.0F, 3.0F)
			.sound(SoundType.WOOD).ignitedByLava(),
		"Rubber Planks", Reg.BlockModel.CUSTOM, Tab.MATERIALS,
		fuelItem(ContextIntProviders.COOKING_TIME_WOOD_BLOCKS));
	public static final Block RUBBER_STAIRS = Reg.block("rubber_stairs", p -> new StairBlock(RUBBER_PLANKS.defaultBlockState(), p),
		BlockBehaviour.Properties.ofFullCopy(RUBBER_PLANKS), "Rubber Stairs",
		Reg.BlockModel.CUSTOM, Tab.MATERIALS,
		fuelItem(ContextIntProviders.COOKING_TIME_WOOD_BLOCKS));
	public static final Block RUBBER_SLAB = Reg.block("rubber_slab", SlabBlock::new, BlockBehaviour.Properties.ofFullCopy(RUBBER_PLANKS),
		"Rubber Slab", Reg.BlockModel.CUSTOM, Tab.MATERIALS,
		fuelItem(ContextIntProviders.COOKING_TIME_WOOD_SLABS));
	public static final Block RUBBER_LEAVES = Reg.block("rubber_leaves",
		p -> new UntintedParticleLeavesBlock(0.01F, ParticleTypes.PALE_OAK_LEAVES, AmbientLeavesBlockSoundPlayer.noAmbientSound(), p),
		Blocks.leavesProperties(SoundType.GRASS), "Rubber Leaves", Reg.BlockModel.CUSTOM, Tab.MATERIALS,
		(block, p) -> new BlockItem(block, p.compostable(ContextIntProviders.COMPOSTABLE_LOW)));
	public static final TreeGrower RUBBER_TREE_GROWER = new TreeGrower("hemicraft_rubber",
		WeightedList.of(HCFeatures.RUBBER_TREE), WeightedList.of(), WeightedList.of(), null);
	public static final Block RUBBER_SAPLING = Reg.block("rubber_sapling", p -> new SaplingBlock(RUBBER_TREE_GROWER, p),
		BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollision().randomTicks().instabreak().sound(SoundType.GRASS)
			.pushReaction(PushReaction.POPPED),
		"Rubber Sapling", Reg.BlockModel.CUSTOM, Tab.MATERIALS,
		(block, p) -> new BlockItem(block, p.compostable(ContextIntProviders.COMPOSTABLE_LOW)
			.cookingFuel(ContextIntProviders.COOKING_TIME_DRY_PLANTS)));
	public static final Item RESIN = flat("sticky_resin", "Sticky Resin");
	public static final Item RUBBER = flat("rubber", "Rubber");

	// --- Marble (Project Red) -----------------------------------------------------------------------------------
	public static final Block MARBLE = Reg.block("marble", Block::new,
		BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops()
			.strength(1.5F, 6.0F),
		"Marble", Reg.BlockModel.CUSTOM, Tab.MATERIALS);
	public static final Block MARBLE_STAIRS = stairs("marble_stairs", MARBLE, "Marble Stairs");
	public static final Block MARBLE_SLAB = slab("marble_slab", MARBLE, "Marble Slab");
	public static final Block MARBLE_WALL = wall("marble_wall", MARBLE, "Marble Wall");
	public static final Block MARBLE_BRICKS = Reg.block("marble_bricks", Block::new, BlockBehaviour.Properties.ofFullCopy(MARBLE),
		"Marble Bricks", Reg.BlockModel.CUSTOM, Tab.MATERIALS);
	public static final Block MARBLE_BRICK_STAIRS = stairs("marble_brick_stairs", MARBLE_BRICKS,
		"Marble Brick Stairs");
	public static final Block MARBLE_BRICK_SLAB = slab("marble_brick_slab", MARBLE_BRICKS, "Marble Brick Slab");
	public static final Block MARBLE_BRICK_WALL = wall("marble_brick_wall", MARBLE_BRICKS, "Marble Brick Wall");

	// --- Volcanic basalt (Project Red's basalt; named apart from the vanilla pillar block) -----------------------
	public static final Block BASALT = Reg.block("volcanic_basalt", Block::new,
		BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops()
			.strength(2.5F, 10.0F).sound(SoundType.BASALT),
		"Volcanic Basalt", Reg.BlockModel.CUSTOM, Tab.MATERIALS);
	public static final StoneSet BASALT_SET = new StoneSet("volcanic_basalt", BASALT, "Volcanic Basalt");
	public static final Block BASALT_COBBLE = Reg.block("volcanic_basalt_cobble", Block::new, BlockBehaviour.Properties.ofFullCopy(BASALT),
		"Volcanic Basalt Cobblestone", Reg.BlockModel.CUSTOM, Tab.MATERIALS);
	public static final StoneSet BASALT_COBBLE_SET = new StoneSet("volcanic_basalt_cobble", BASALT_COBBLE, "Volcanic Basalt Cobblestone");
	public static final Block BASALT_BRICKS = Reg.block("volcanic_basalt_bricks", Block::new, BlockBehaviour.Properties.ofFullCopy(BASALT),
		"Volcanic Basalt Bricks", Reg.BlockModel.CUSTOM, Tab.MATERIALS);
	public static final StoneSet BASALT_BRICK_SET = new StoneSet("volcanic_basalt_brick", BASALT_BRICKS, "Volcanic Basalt Brick");

	// --- Tools used for materials -------------------------------------------------------------------------------
	public static final Item TREETAP = Reg.item("treetap", TreetapItem::new, new Item.Properties().durability(16),
		"Treetap", Reg.ItemModel.HANDHELD, Tab.TOOLS);
	public static final Item FORGE_HAMMER = Reg.item("forge_hammer", ForgeHammerItem::new, new Item.Properties().durability(80),
		"Forge Hammer", Reg.ItemModel.HANDHELD, Tab.TOOLS);

	/** Stairs, slab and wall of a stone. */
	public static final class StoneSet {
		public final Block base;
		public final Block stairs;
		public final Block slab;
		public final Block wall;

		public StoneSet(String name, Block base, String en) {
			this.base = base;
			this.stairs = Materials.stairs(name + "_stairs", base, en + " Stairs");
			this.slab = Materials.slab(name + "_slab", base, en + " Slab");
			this.wall = Materials.wall(name + "_wall", base, en + " Wall");
		}
	}

	/** Every block with stairs, a slab and a wall of its own. */
	public static java.util.List<StoneSet> blockSets() {
		return java.util.List.of(BASALT_SET, BASALT_COBBLE_SET, BASALT_BRICK_SET, dev.hemicraft.worldgen.RuinContent.RUSTY_SET);
	}

	private Materials() {
	}

	private static Item flat(String name, String en) {
		return Reg.item(name, en, Reg.ItemModel.FLAT, Tab.MATERIALS);
	}

	private static Block stairs(String name, Block base, String names) {
		return Reg.block(name, p -> new StairBlock(base.defaultBlockState(), p), BlockBehaviour.Properties.ofFullCopy(base), names,
			Reg.BlockModel.CUSTOM, Tab.MATERIALS);
	}

	private static Block slab(String name, Block base, String names) {
		return Reg.block(name, SlabBlock::new, BlockBehaviour.Properties.ofFullCopy(base), names, Reg.BlockModel.CUSTOM, Tab.MATERIALS);
	}

	private static Block wall(String name, Block base, String names) {
		return Reg.block(name, WallBlock::new, BlockBehaviour.Properties.ofFullCopy(base).forceSolidOn(), names,
			Reg.BlockModel.CUSTOM, Tab.MATERIALS);
	}

	/** Burning time is an item component since 26.3, so wooden blocks must ask for it. */
	static BiFunction<Block, Item.Properties, Item> fuelItem(ResourceKey<ContextIntProvider> burnTime) {
		return (block, p) -> new BlockItem(block, p.cookingFuel(burnTime));
	}

	/** Triggers class loading, which registers everything above. */
	public static void init() {
		RubberWood.init();
		BasaltOres.init();
		dev.hemicraft.HeMiCraft.LOGGER.debug("Materials registered ({} blocks, {} items so far)", Reg.blocks().size(),
			Reg.items().size());
	}
}

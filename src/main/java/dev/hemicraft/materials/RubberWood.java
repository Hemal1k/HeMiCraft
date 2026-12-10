package dev.hemicraft.materials;

import dev.hemicraft.core.registry.Reg;
import dev.hemicraft.core.registry.Tab;
import net.fabricmc.fabric.api.item.v1.BlockTransformerHelper;
import net.fabricmc.fabric.api.object.builder.v1.block.type.BlockSetTypeBuilder;
import net.fabricmc.fabric.api.object.builder.v1.block.type.WoodTypeBuilder;
import net.fabricmc.fabric.api.registry.FlammableBlockRegistry;
import dev.hemicraft.HeMiCraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.PressurePlateBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.ShelfBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.entity.BlockEntityTypes;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProvider;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;

import java.util.List;
import java.util.function.Function;

/** The rest of the rubber wood set (ADR-0036), so rubber wood can be used like every vanilla wood. */
public final class RubberWood {
	public static final BlockSetType SET_TYPE = new BlockSetTypeBuilder().register(HeMiCraft.id("rubber"));
	public static final WoodType WOOD_TYPE = new WoodTypeBuilder().register(HeMiCraft.id("rubber"), SET_TYPE);

	public static final Block STRIPPED_LOG = fuel("stripped_rubber_log", RotatedPillarBlock::new,
		Blocks.logProperties(MapColor.TERRACOTTA_WHITE, MapColor.TERRACOTTA_WHITE, SoundType.WOOD),
		"Stripped Rubber Log", ContextIntProviders.COOKING_TIME_WOOD_BLOCKS);
	public static final Block STRIPPED_WOOD = fuel("stripped_rubber_wood", RotatedPillarBlock::new,
		Blocks.logProperties(MapColor.TERRACOTTA_WHITE, MapColor.TERRACOTTA_WHITE, SoundType.WOOD),
		"Stripped Rubber Wood", ContextIntProviders.COOKING_TIME_WOOD_BLOCKS);
	public static final Block FENCE = fuel("rubber_fence", FenceBlock::new, wood().strength(2.0F, 3.0F).sound(SoundType.WOOD),
		"Rubber Fence", ContextIntProviders.COOKING_TIME_WOOD_BLOCKS);
	public static final Block FENCE_GATE = fuel("rubber_fence_gate", p -> new FenceGateBlock(WOOD_TYPE, p),
		wood().strength(2.0F, 3.0F).forceSolidOn(), "Rubber Fence Gate",
		ContextIntProviders.COOKING_TIME_WOOD_BLOCKS);
	public static final Block DOOR = Reg.block("rubber_door", p -> new DoorBlock(SET_TYPE, p),
		wood().strength(3.0F).noOcclusion().pushReaction(PushReaction.POPPED), "Rubber Door",
		Reg.BlockModel.CUSTOM, Tab.MATERIALS,
		(block, p) -> new DoubleHighBlockItem(block, p.cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_ITEMS_LARGE)));
	public static final Block TRAPDOOR = fuel("rubber_trapdoor", p -> new TrapDoorBlock(SET_TYPE, p),
		wood().strength(3.0F).noOcclusion().isValidSpawn(Blocks::never), "Rubber Trapdoor",
		ContextIntProviders.COOKING_TIME_WOOD_BLOCKS);
	public static final Block BUTTON = fuel("rubber_button", p -> new ButtonBlock(SET_TYPE, 30, p), Blocks.buttonProperties(),
		"Rubber Button", ContextIntProviders.COOKING_TIME_WOOD_ITEMS_EXTRA_SMALL);
	public static final Block PRESSURE_PLATE = fuel("rubber_pressure_plate", p -> new PressurePlateBlock(SET_TYPE, p),
		wood().forceSolidOn().noCollision().strength(0.5F).pushReaction(PushReaction.POPPED),
		"Rubber Pressure Plate", ContextIntProviders.COOKING_TIME_WOOD_BLOCKS);
	public static final Block SHELF = Reg.block("rubber_shelf", ShelfBlock::new, wood().sound(SoundType.SHELF).strength(2.0F, 3.0F),
		"Rubber Shelf", Reg.BlockModel.CUSTOM, Tab.MATERIALS,
		(block, p) -> new BlockItem(block, p.component(DataComponents.CONTAINER, ItemContainerContents.EMPTY)
			.cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_BLOCKS)));
	public static final Block POTTED_SAPLING = Reg.block("potted_rubber_sapling", p -> new FlowerPotBlock(Materials.RUBBER_SAPLING, p),
		Blocks.flowerPotProperties(), "Potted Rubber Sapling", Reg.BlockModel.CUSTOM, null, null);

	private RubberWood() {
	}

	private static BlockBehaviour.Properties wood() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).instrument(NoteBlockInstrument.BASS).ignitedByLava();
	}

	private static Block fuel(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties, String names,
			ResourceKey<ContextIntProvider> burnTime) {
		return Reg.block(name, factory, properties, names, Reg.BlockModel.CUSTOM, Tab.MATERIALS, Materials.fuelItem(burnTime));
	}

	/** Registers the blocks and their vanilla behaviour: axe stripping, fire, shelf storage. */
	static void init() {
		BlockTransformerHelper.registerStripping(Materials.RUBBER_LOG, STRIPPED_LOG);
		BlockTransformerHelper.registerStripping(Materials.RUBBER_WOOD, STRIPPED_WOOD);
		BlockEntityTypes.SHELF.addValidBlock(SHELF);
		FlammableBlockRegistry fire = FlammableBlockRegistry.getDefaultInstance();
		for (Block log : List.of(Materials.RUBBER_LOG, Materials.RUBBER_WOOD, STRIPPED_LOG, STRIPPED_WOOD)) {
			fire.add(log, 5, 5);
		}
		for (Block planks : List.of(Materials.RUBBER_PLANKS, Materials.RUBBER_STAIRS, Materials.RUBBER_SLAB, FENCE, FENCE_GATE)) {
			fire.add(planks, 5, 20);
		}
		fire.add(SHELF, 30, 20);
		fire.add(Materials.RUBBER_LEAVES, 30, 60);
	}
}

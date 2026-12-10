package dev.hemicraft.datagen.ruins;

import dev.hemicraft.datagen.ruins.Building.Roof;
import dev.hemicraft.processing.ProcessingContent;
import dev.hemicraft.redstone.RedstoneContent;
import dev.hemicraft.worldgen.VanillaLoot;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** The engineer's workshop, in the materials of each kind of village. Nothing here is ruined. */
final class VillagePlans {
	private VillagePlans() {
	}

	static Plan workshop(String village) {
		return switch (village) {
			case "desert" -> build(3, Blocks.SMOOTH_SANDSTONE, Blocks.CUT_SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.SANDSTONE, Roof.FLAT);
			case "savanna" -> build(4, Blocks.ACACIA_PLANKS, Blocks.ACACIA_LOG, Blocks.ACACIA_PLANKS, Blocks.COARSE_DIRT, Roof.GABLE);
			case "snowy" -> build(5, Blocks.SPRUCE_PLANKS, Blocks.STRIPPED_SPRUCE_LOG, Blocks.SPRUCE_PLANKS, Blocks.COBBLESTONE, Roof.GABLE);
			case "taiga" -> build(6, Blocks.COBBLESTONE, Blocks.SPRUCE_LOG, Blocks.SPRUCE_PLANKS, Blocks.COBBLESTONE, Roof.GABLE);
			default -> build(7, Blocks.COBBLESTONE, Blocks.OAK_LOG, Blocks.OAK_PLANKS, Blocks.COBBLESTONE, Roof.GABLE);
		};
	}

	private static Plan build(long seed, Block wall, Block frame, Block roof, Block floor, Roof shape) {
		Plan plan = new Plan(11, 13, 11, seed);
		Building house = new Building(plan, wall::defaultBlockState, frame, roof);
		house.add(1, 1, 9, 6, 1, 4, shape);
		house.add(4, 6, 9, 10, 1, 4, shape);
		house.draw(floor::defaultBlockState);
		house.door(5, 1, 2, floor::defaultBlockState);
		plan.set(2, 1, 5, RedstoneContent.PROJECT_BENCH);
		plan.set(3, 1, 5, ProcessingContent.MACHINE_CASING);
		plan.set(2, 1, 2, Blocks.BARREL);
		plan.chest(8, 1, 9, Direction.NORTH, VanillaLoot.WORKSHOP);
		plan.set(5, 1, 9, Blocks.SMITHING_TABLE);
		plan.set(6, 1, 9, ProcessingContent.MACHINE_CASING);
		plan.set(8, 1, 2, Blocks.CRAFTING_TABLE);
		plan.set(8, 2, 2, Blocks.LANTERN);
		plan.set(2, 2, 2, Blocks.LANTERN);
		plan.set(6, 2, 9, Blocks.LANTERN);
		plan.box(9, 1, 9, 9, 8, 9, Blocks.BRICKS);
		plan.set(9, 9, 9, Blocks.CAMPFIRE);
		plan.connector(5, 1, 0, Direction.NORTH, "minecraft:building_entrance", "minecraft:empty", "minecraft:air", 0);
		return plan;
	}
}

package dev.hemicraft.datagen.ruins;

import static dev.hemicraft.datagen.ruins.RuinPlans.concrete;
import static dev.hemicraft.datagen.ruins.RuinPlans.mix;
import static dev.hemicraft.datagen.ruins.RuinPlans.plating;

import dev.hemicraft.logistics.LogisticsContent;
import dev.hemicraft.redstone.RedstoneContent;
import dev.hemicraft.worldgen.RuinContent;
import dev.hemicraft.worldgen.RuinKind;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

/** The laboratory behind the bunker. Passages are 5 × 5 outside, and every door is 3 × 3. */
final class LabPlans {
	private LabPlans() {
	}

	private static Plan hollow(long seed, int width, int height, int depth) {
		Plan plan = new Plan(width, height, depth, seed);
		plan.box(0, 0, 0, width - 1, height - 1, depth - 1, () -> concrete(plan));
		plan.box(1, 1, 1, width - 2, height - 2, depth - 2, Blocks.AIR);
		return plan;
	}

	private static BlockState light(DyeColor colour) {
		return RedstoneContent.LAMPS.get(colour).defaultBlockState(); // no power in a ruin, so no light
	}

	/** An opening in an outer wall; x, z is the middle of the doorstep. */
	static void door(Plan plan, int x, int y, int z, Direction side, String pool, int priority) {
		int dx = side.getAxis() == Direction.Axis.Z ? 1 : 0;
		plan.box(x - dx, y, z - (1 - dx), x + dx, y + 2, z + (1 - dx), Blocks.AIR);
		plan.connector(x, y, z, side, "lab", pool, "minecraft:air", priority);
	}

	private static Plan room(Plan plan) {
		door(plan, plan.width / 2, 1, 0, Direction.NORTH, "minecraft:empty", 0);
		return plan;
	}

	static Plan corridor(long seed) {
		Plan plan = hollow(seed, 5, 5, 11);
		plan.set(2, 4, 5, plan.random.nextBoolean() ? light(DyeColor.RED) : RedstoneContent.LAMPS.get(DyeColor.RED).defaultBlockState());
		plan.set(1, 3, 2 + plan.random.nextInt(7), Blocks.COBWEB);
		plan.box(2, 0, 0, 2, 0, 10, () -> plating(plan));
		plan.collapse(plan.random.nextInt(5), 4, 2 + plan.random.nextInt(7), 1.8, 0);
		door(plan, 2, 1, 0, Direction.NORTH, RuinPieces.PASSAGE, 2);
		door(plan, 2, 1, 10, Direction.SOUTH, RuinPieces.PASSAGE, 2);
		return plan;
	}

	/** Goes on ahead, with a room on each side. */
	static Plan crossing(long seed) {
		Plan plan = hollow(seed, 5, 5, 5);
		plan.set(2, 4, 2, light(DyeColor.WHITE));
		door(plan, 2, 1, 0, Direction.NORTH, RuinPieces.PASSAGE, 2);
		door(plan, 2, 1, 4, Direction.SOUTH, RuinPieces.PASSAGE, 2);
		door(plan, 0, 1, 2, Direction.WEST, RuinPieces.ROOM, 1);
		door(plan, 4, 1, 2, Direction.EAST, RuinPieces.ROOM, 1);
		return plan;
	}

	/** Six blocks down. */
	static Plan stairs(long seed) {
		Plan plan = new Plan(5, 11, 10, seed);
		for (int z = 0; z < 10; z++) {
			int floor = Math.clamp(7 - z, 0, 6);
			plan.box(0, floor, z, 4, floor + 4, z, () -> concrete(plan));
			plan.box(1, floor + 1, z, 3, floor + 3, z, Blocks.AIR);
			if (z > 1 && z < 8) {
				plan.box(1, floor + 4, z, 3, floor + 4, z, Blocks.AIR);
				plan.box(0, floor + 5, z, 4, floor + 5, z, () -> concrete(plan));
				plan.box(0, floor + 4, z, 0, floor + 4, z, () -> concrete(plan));
				plan.box(1, floor + 1, z, 3, floor + 1, z,
					() -> Blocks.DEEPSLATE_TILE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
			}
		}
		plan.set(4, 8, 4, light(DyeColor.RED));
		door(plan, 2, 7, 0, Direction.NORTH, RuinPieces.PASSAGE, 2);
		door(plan, 2, 1, 9, Direction.SOUTH, RuinPieces.PASSAGE, 2);
		return plan;
	}

	/** Observation cells behind glass. One of them is not empty. */
	static Plan cells(long seed) {
		Plan plan = hollow(seed, 15, 7, 13);
		plan.set(7, 6, 4, light(DyeColor.CYAN));
		for (int x = 1; x <= 13; x += 4) {
			plan.box(x - 1, 1, 8, x - 1, 5, 11, () -> concrete(plan));
		}
		plan.box(1, 1, 8, 13, 5, 8, () -> plan.random.nextInt(8) == 0 ? Blocks.AIR.defaultBlockState() : Blocks.STAINED_GLASS.pick(DyeColor.CYAN).defaultBlockState());
		for (int x = 4; x <= 12; x += 4) {
			plan.box(x, 1, 8, x, 5, 11, () -> concrete(plan));
		}
		plan.spawner(6, 1, 10, "minecraft:zombie");
		plan.chest(10, 1, 11, Direction.NORTH, RuinKind.BUNKER.loot());
		// lab benches facing the glass, one instrument left on each
		for (int x : new int[]{2, 10}) {
			plan.box(x, 1, 4, x + 2, 1, 4, () -> Blocks.SMOOTH_STONE_SLAB.defaultBlockState()
				.setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP));
			plan.set(x + 1, 2, 4, RuinContent.DERELICT_MACHINE);
			plan.set(x, 2, 4, Blocks.BREWING_STAND);
			plan.set(x + 2, 2, 4, Blocks.FLOWER_POT);
		}
		plan.set(1, 5, 1, Blocks.COBWEB);
		return room(plan);
	}

	static Plan quarters(long seed) {
		Plan plan = hollow(seed, 13, 6, 11);
		plan.set(6, 5, 5, light(DyeColor.ORANGE));
		for (int x : new int[]{1, 11}) {
			for (int z = 2; z <= 8; z += 3) {
				plan.box(x, 1, z, x, 1, z + 1, Blocks.WOOL.pick(plan.random.nextBoolean() ? DyeColor.GRAY : DyeColor.BROWN));
				plan.box(x, 3, z, x, 3, z + 1, Blocks.SPRUCE_PLANKS);
			}
		}
		plan.box(5, 1, 5, 7, 1, 6, Blocks.SPRUCE_PLANKS);
		plan.set(6, 2, 5, Blocks.FLOWER_POT);
		plan.box(3, 1, 9, 9, 3, 9, () -> mix(plan, Blocks.BOOKSHELF, Blocks.AIR, Blocks.COBWEB));
		plan.barrel(6, 1, 9, RuinKind.LOST_TOWN.loot());
		return room(plan);
	}

	/**
	 * The emergency power room: two diesel generator sets on concrete plinths, each a radiator, an engine and an
	 * alternator in a line, with the exhaust through the roof; day tanks in the corners, a switchboard on the back wall
	 * and a crane beam over the sets for lifting cylinder heads.
	 */
	static Plan generators(long seed) {
		Plan plan = hollow(seed, 15, 8, 13);
		plan.set(7, 7, 6, light(DyeColor.WHITE));
		plan.box(5, 0, 1, 9, 0, 11, Blocks.SMOOTH_STONE);
		for (int x : new int[]{2, 10}) {
			plan.box(x, 1, 3, x + 2, 1, 10, Blocks.POLISHED_DEEPSLATE);
			plan.box(x, 2, 3, x + 2, 3, 3, Blocks.IRON_BARS);
			plan.box(x, 2, 4, x + 2, 2, 7, RuinContent.DERELICT_MACHINE);
			plan.box(x + 1, 3, 4, x + 1, 3, 7, RuinContent.DERELICT_MACHINE);
			plan.box(x, 2, 8, x + 2, 3, 9, Blocks.COPPER_BLOCK.weathering().oxidized());
			plan.set(x + 1, 2, 10, RuinContent.RUSTY_PLATING);
			plan.box(x + 1, 4, 5, x + 1, 7, 5, LogisticsContent.MINING_PIPE);
		}
		// day tanks feeding the engines
		plan.box(1, 1, 1, 1, 3, 1, LogisticsContent.TANK);
		plan.box(13, 1, 1, 13, 3, 1, LogisticsContent.TANK);
		// the switchboard, its breakers off and its lamps dark
		plan.box(5, 1, 11, 9, 3, 11, Blocks.POLISHED_BLACKSTONE);
		for (int x = 5; x <= 9; x++) {
			plan.set(x, 3, 11, x % 2 == 0 ? light(DyeColor.RED) : light(DyeColor.LIME));
			plan.set(x, 2, 10, Blocks.LEVER);
		}
		// the crane beam with its hook
		plan.box(1, 6, 7, 13, 6, 7, RuinPlans::girder);
		plan.box(11, 4, 7, 11, 5, 7, Blocks.IRON_CHAIN);
		plan.chest(13, 1, 10, Direction.WEST, RuinKind.FACTORY.loot());
		plan.set(1, 6, 11, Blocks.COBWEB);
		plan.set(13, 5, 2, Blocks.COBWEB);
		return room(plan);
	}

	/** The hall with the ring the laboratory was built for. */
	static Plan core(long seed) {
		Plan plan = hollow(seed, 25, 15, 25);
		for (int x = 1; x <= 23; x++) {
			for (int z = 1; z <= 23; z++) {
				double distance = Math.hypot(x - 12, z - 12);
				if (distance > 7.2 && distance < 9.4) {
					// the storage ring: magnets in alternating colours round the beam pipe, on a deepslate yoke
					int sector = (int) Math.floor((Math.atan2(z - 12, x - 12) + Math.PI) / (Math.PI / 6));
					BlockState magnet = Blocks.CONCRETE.pick(sector % 2 == 0 ? DyeColor.BLUE : DyeColor.RED).defaultBlockState();
					plan.set(x, 5, z, Blocks.POLISHED_DEEPSLATE);
					plan.set(x, 7, z, magnet);
					plan.set(x, 6, z, distance > 7.9 && distance < 8.8 ? Blocks.IRON_BLOCK.defaultBlockState() : magnet);
					if ((x == 12 || z == 12) && distance > 7.9 && distance < 8.8) {
						plan.box(x, 1, z, x, 4, z, Blocks.POLISHED_DEEPSLATE);
						plan.set(x, 6, z, light(DyeColor.LIGHT_BLUE));
					}
				} else if (distance < 3.2) {
					plan.set(x, 0, z, RuinContent.RUSTY_PLATING);
				}
			}
		}
		plan.box(11, 1, 11, 13, 1, 13, Blocks.POLISHED_DEEPSLATE);
		plan.box(12, 2, 12, 12, 3, 12, RuinContent.DERELICT_MACHINE);
		plan.set(12, 4, 12, light(DyeColor.LIGHT_BLUE));
		plan.box(12, 9, 12, 12, 13, 12, Blocks.IRON_CHAIN);
		for (int x : new int[]{4, 20}) {
			for (int z : new int[]{4, 20}) {
				plan.box(x, 1, z, x, 13, z, Blocks.POLISHED_DEEPSLATE);
				plan.set(x, 14, z, light(DyeColor.RED));
			}
		}
		plan.chest(12, 2, 11, Direction.NORTH, RuinKind.BUNKER.loot());
		plan.chest(12, 1, 23, Direction.NORTH, RuinKind.BUNKER.loot());
		plan.spawner(5, 1, 12, "minecraft:skeleton");
		plan.spawner(19, 1, 12, "minecraft:zombie");
		plan.collapse(17, 6, 18, 3, 0);
		return room(plan);
	}

	/** The end of a passage: fallen rock. */
	static Plan cap(long seed) {
		Plan plan = new Plan(5, 5, 2, seed);
		plan.box(0, 0, 0, 4, 4, 1, () -> mix(plan, Blocks.COBBLED_DEEPSLATE, Blocks.GRAVEL, Blocks.STONE));
		plan.connector(2, 1, 0, Direction.NORTH, "lab", "minecraft:empty", "minecraft:cobblestone", 0);
		return plan;
	}
}

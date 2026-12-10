package dev.hemicraft.datagen.ruins;

import static dev.hemicraft.datagen.ruins.RuinPlans.brick;
import static dev.hemicraft.datagen.ruins.RuinPlans.concrete;
import static dev.hemicraft.datagen.ruins.RuinPlans.mix;
import static dev.hemicraft.datagen.ruins.RuinPlans.oldStone;
import static dev.hemicraft.datagen.ruins.RuinPlans.plating;

import dev.hemicraft.datagen.ruins.Building.Roof;
import dev.hemicraft.logistics.LogisticsContent;
import dev.hemicraft.redstone.RedstoneContent;
import dev.hemicraft.worldgen.RuinContent;
import dev.hemicraft.worldgen.RuinKind;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;

/** The lost town: everything stands with its front at z = 0 and one connector in the doorway. */
final class TownPlans {
	private TownPlans() {
	}

	private static BlockState road(Plan plan) {
		return mix(plan, Blocks.COBBLESTONE, Blocks.GRAVEL, Blocks.ANDESITE, Blocks.COARSE_DIRT, Blocks.MOSSY_COBBLESTONE);
	}

	private static void lampPost(Plan plan, int x, int z) {
		int high = plan.random.nextInt(3) == 0 ? 1 + plan.random.nextInt(3) : 4;
		plan.box(x, 1, z, x, high, z, Blocks.POLISHED_BLACKSTONE_WALL);
		if (high == 4) {
			plan.set(x, 5, z, RedstoneContent.LAMPS.get(DyeColor.ORANGE).defaultBlockState());
		}
	}

	// --- Square and streets ------------------------------------------------------------------------------------

	/** The square, with a clock tower or a monument to the gear; a street leaves on every side. */
	static Plan square(long seed, int variant) {
		Plan plan = new Plan(27, 36, 27, seed);
		plan.tube(13, 13, 0, 0, y -> 13.4, 1.6, () -> oldStone(plan), () -> road(plan));
		plan.box(11, 0, 0, 15, 0, 26, () -> road(plan));
		plan.box(0, 0, 11, 26, 0, 15, () -> road(plan));
		if (variant == 1) {
			plan.tube(13, 13, 1, 3, y -> 5.4 - y, 9, () -> oldStone(plan), Blocks.AIR::defaultBlockState);
			for (int x = 4; x <= 22; x++) {
				for (int y = 4; y <= 22; y++) {
					double distance = Math.hypot(x - 13, y - 12);
					boolean tooth = Math.floorMod((int) Math.round(Math.atan2(y - 12, x - 13) / Math.PI * 8), 2) == 0;
					if (distance < (tooth ? 8.9 : 7.2) && distance > 4.4 || distance < 2 && distance > 0.9 || distance < 5 && (x == 13 || y == 12)) {
						plan.box(x, y, 12, x, y, 14, () -> mix(plan, Blocks.CUT_COPPER.weathering().weathered(), Blocks.CUT_COPPER.weathering().weathered(),
							RuinContent.RUSTY_PLATING));
					}
				}
			}
			plan.box(13, 3, 13, 13, 5, 13, RuinContent.RUSTY_PLATING);
			plan.chest(13, 4, 11, Direction.NORTH, RuinKind.LOST_TOWN.loot());
			plan.set(13, 3, 11, Blocks.STONE_BRICKS);
			plan.box(13, 1, 11, 13, 2, 11, Blocks.STONE_BRICKS);
		} else {
			int high = 20 + variant * 2;
			plan.tube(13, 13, 1, high, y -> y % 10 == 0 ? 5.1 : 4.3, 1.5, () -> plan.at()[1] % 10 == 0 ? oldStone(plan) : brick(plan),
				() -> (plan.at()[1] % 10 == 0 ? Blocks.SPRUCE_PLANKS : Blocks.AIR).defaultBlockState());
			plan.tube(13, 13, high + 1, high + 9, y -> 5.4 - (y - high) * 0.6, 1.4,
				() -> mix(plan, Blocks.CUT_COPPER.weathering().weathered(), RuinContent.RUSTY_PLATING), Blocks.AIR::defaultBlockState);
			plan.walls(9, 12, 9, 17, 18, 17, () -> brick(plan));
			plan.walls(8, 19, 8, 18, 19, 18, () -> oldStone(plan));
			for (int a = -2; a <= 2; a++) {
				for (int b = -2; b <= 2; b++) {
					if (Math.abs(a) + Math.abs(b) < 4) {
						Block face = a == 0 && b >= 0 || b == 0 && a >= 0 ? Blocks.CONCRETE.pick(DyeColor.BLACK) : Blocks.CALCITE;
						for (int side : new int[]{9, 17}) {
							plan.set(13 + a, 15 + b, side, face);
							plan.set(side, 15 + b, 13 + a, face);
						}
					}
				}
			}
			plan.box(13, 1, 8, 13, 3, 10, Blocks.AIR);
			plan.box(13, 1, 17, 13, high, 17, () -> brick(plan));
			for (int y = 1; y <= high; y++) {
				plan.set(13, y, 16, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
			}
			plan.chest(11, 11, 13, Direction.EAST, RuinKind.LOST_TOWN.loot());
			plan.collapse(16, high + 7, 10, 2 + plan.random.nextDouble() * 3, 0);
		}
		for (int x : new int[]{6, 20}) {
			for (int z : new int[]{6, 20}) {
				lampPost(plan, x, z);
			}
		}
		Aging.age(plan, 0.3, 13);
		plan.vines(5);
		for (Direction side : Direction.Plane.HORIZONTAL) {
			plan.connector(13 + side.getStepX() * 13, 1, 13 + side.getStepZ() * 13, side, "street", RuinPieces.ROAD, "minecraft:air", 2);
		}
		return plan;
	}

	private static Plan streetPlan(long seed, int width, int length) {
		// tall, so that nothing is ever built over a street
		Plan plan = new Plan(width, 24, length, seed);
		for (int z = 0; z < length; z++) {
			for (int x = 0; x < width; x++) {
				int edge = Math.min(x, width - 1 - x);
				double hole = plan.noise(x / 2.4, 0, z / 2.4, 2);
				if (hole < (edge == 0 ? 0.50 : edge == 1 ? 0.64 : 0.74)) {
					plan.set(x, 0, z, () -> edge == 0 ? oldStone(plan) : road(plan));
				} else if (hole > 0.84) {
					plan.set(x, 0, z, Blocks.COARSE_DIRT);
				}
			}
		}
		return plan;
	}

	private static void streetEnds(Plan plan) {
		plan.connector(3, 1, 0, Direction.NORTH, "street", RuinPieces.STREET, "minecraft:structure_void", 2);
		plan.connector(3, 1, plan.depth - 1, Direction.SOUTH, "street", RuinPieces.STREET, "minecraft:structure_void", 2);
	}

	/** A street with two plots on each side, or with one large plot. */
	static Plan street(long seed, int length, boolean works) {
		Plan plan = streetPlan(seed, 7, length);
		streetEnds(plan);
		for (int z : works ? new int[]{length / 2} : new int[]{5, 17}) {
			String pool = works ? RuinPieces.WORKS : RuinPieces.LOT;
			plan.connector(0, 1, z, Direction.WEST, "plot", "building", pool, "minecraft:structure_void", works ? 1 : 0);
			plan.connector(6, 1, z, Direction.EAST, "plot", "building", pool, "minecraft:structure_void", works ? 1 : 0);
		}
		lampPost(plan, 0, 11);
		lampPost(plan, 6, works ? 23 : 12);
		return plan;
	}

	static Plan crossing(long seed) {
		Plan plan = streetPlan(seed, 7, 7);
		for (Direction side : Direction.Plane.HORIZONTAL) {
			plan.connector(3 + side.getStepX() * 3, 1, 3 + side.getStepZ() * 3, side, "street", RuinPieces.ROAD, "minecraft:structure_void", 2);
		}
		return plan;
	}

	static Plan streetEnd(long seed) {
		Plan plan = streetPlan(seed, 7, 5);
		for (int x = 0; x < 7; x++) {
			for (int z = 2; z < 5; z++) {
				if (plan.random.nextInt(5) < z - 1) {
					plan.set(x, 0, z, (BlockState) null);
				}
			}
		}
		plan.connector(3, 1, 0, Direction.NORTH, "street", "minecraft:empty", "minecraft:structure_void", 0);
		return plan;
	}

	/** A finished plot: aged, with vines and the connector in the doorway. */
	private static Plan plot(Plan plan, int x, double wear) {
		Aging.age(plan, wear, x);
		plan.vines(7);
		plan.connector(x, 1, 0, Direction.NORTH, "building", "minecraft:empty", "minecraft:air", 0);
		return plan;
	}

	private static double wear(Plan plan) {
		return 0.15 + plan.random.nextDouble() * 0.85;
	}

	private static int pick(Plan plan, int from, int to) {
		return from + plan.random.nextInt(to - from + 1);
	}

	private static Roof pick(Plan plan, Roof... roofs) {
		return roofs[plan.random.nextInt(roofs.length)];
	}

	private static BlockState stone(Plan plan) {
		return mix(plan, Blocks.SMOOTH_STONE, Blocks.ANDESITE, Blocks.COBBLESTONE, Blocks.GRAVEL);
	}

	private static void barrel(Plan plan, Building house) {
		for (int i = 0; i < 12; i++) {
			int[] at = house.corner();
			if (at != null) {
				plan.barrel(at[0], at[1], at[2], RuinKind.LOST_TOWN.loot());
				return;
			}
		}
	}

	// --- Plots up to 11 blocks wide ------------------------------------------------------------------------------

	static Plan house(long seed) {
		Plan plan = new Plan(11, 24, 13, seed);
		Building house = Building.townHouse(plan);
		int storeys = pick(plan, 1, 3);
		int front = pick(plan, 1, 3);
		int x0 = pick(plan, 1, 2);
		int x1 = pick(plan, 8, 9);
		int back = pick(plan, 7, 9);
		house.add(x0, front, x1, back, storeys, 4, pick(plan, Roof.GABLE, Roof.GABLE, Roof.SHED));
		if (plan.random.nextInt(3) > 0) {
			boolean left = plan.random.nextBoolean();
			house.add(left ? x0 : 5, back, left ? 5 : x1, 11, pick(plan, 1, storeys), 4, pick(plan, Roof.SHED, Roof.FLAT, Roof.GABLE));
		}
		house.draw(() -> oldStone(plan));
		house.door(5, 1, 2, () -> road(plan));
		int chimney = pick(plan, x0 + 1, 4);
		plan.box(chimney, 1, back, chimney, storeys * 4 + 4 + plan.random.nextInt(3), back, () -> brick(plan));
		house.furnish(pick(plan, 2, 6), Blocks.BOOKSHELF, Blocks.FURNACE, Blocks.CRAFTING_TABLE, Blocks.BARREL, Blocks.LOOM, Blocks.COBWEB);
		if (plan.random.nextBoolean()) {
			barrel(plan, house);
		}
		return plot(plan, 5, wear(plan));
	}

	static Plan flats(long seed) {
		Plan plan = new Plan(11, 36, 13, seed);
		boolean bricks = plan.random.nextInt(3) == 0;
		// brick tenements, or a block of large prefabricated concrete panels with a joint at every floor
		Building house = new Building(plan, () -> bricks ? brick(plan) : plan.at()[1] % 4 == 0 ? Blocks.SMOOTH_STONE.defaultBlockState()
			: mix(plan, Blocks.CONCRETE.pick(DyeColor.LIGHT_GRAY), Blocks.CONCRETE.pick(DyeColor.LIGHT_GRAY), Blocks.POLISHED_ANDESITE),
			bricks ? Blocks.STONE_BRICKS : Blocks.CONCRETE.pick(DyeColor.GRAY), Blocks.DEEPSLATE_TILES);
		int front = pick(plan, 2, 3);
		int storeys = pick(plan, 3, 7);
		boolean left = plan.random.nextBoolean();
		house.add(left ? 0 : 2, front, left ? 8 : 10, pick(plan, 8, 9), storeys, 4, Roof.FLAT);
		house.add(left ? 4 : 0, pick(plan, 5, 6), left ? 10 : 6, 12, Math.max(2, storeys + pick(plan, -3, 1)), 4, Roof.FLAT);
		house.draw(() -> oldStone(plan));
		for (int s = 1; s < storeys; s++) {
			for (int x = 3; x <= 7; x += 4) {
				if (plan.random.nextInt(3) > 0) {
					plan.box(x - 1, s * 4, front - 1, x, s * 4, front - 1, Blocks.SMOOTH_STONE);
					plan.box(x - 1, s * 4 + 1, front - 1, x, s * 4 + 1, front - 1, Blocks.IRON_BARS);
					plan.box(x, s * 4 + 1, front, x, s * 4 + 2, front, Blocks.AIR);
				}
			}
		}
		house.door(5, 1, 2, () -> road(plan));
		house.furnish(8, Blocks.BOOKSHELF, Blocks.FURNACE, Blocks.CRAFTING_TABLE, Blocks.BARREL, Blocks.COBWEB);
		barrel(plan, house);
		barrel(plan, house);
		plan.collapse(plan.random.nextInt(11), storeys * 4, plan.random.nextInt(13), 3 + plan.random.nextDouble() * 5, 0);
		return plot(plan, 5, wear(plan));
	}

	static Plan workshop(long seed) {
		Plan plan = new Plan(11, 14, 13, seed);
		Building house = new Building(plan, () -> brick(plan), plan.random.nextBoolean() ? RuinContent.RUSTY_PLATING : Blocks.STONE_BRICKS,
			RuinContent.RUSTY_PLATING);
		int back = pick(plan, 8, 10);
		int x0 = pick(plan, 0, 2);
		house.add(x0, pick(plan, 1, 3), pick(plan, 8, 10), back, 1, pick(plan, 4, 5), pick(plan, Roof.SHED, Roof.SAW, Roof.ARCH, Roof.GABLE));
		if (plan.random.nextBoolean()) {
			house.add(x0, back, pick(plan, 5, 8), 12, 1, 3, Roof.SHED);
		}
		house.draw(() -> stone(plan));
		house.door(5, 3, 3, () -> road(plan));
		house.furnish(pick(plan, 3, 7), RuinContent.DERELICT_MACHINE, RuinContent.DERELICT_MACHINE, Blocks.ANVIL, Blocks.SMITHING_TABLE, Blocks.BARREL);
		barrel(plan, house);
		return plot(plan, 5, wear(plan));
	}

	static Plan waterTower(long seed) {
		Plan plan = new Plan(11, 26, 12, seed);
		int legs = pick(plan, 8, 14);
		double radius = 3.2 + plan.random.nextDouble() * 1.4;
		plan.tube(5, 6, 0, 0, y -> 5, 5, () -> road(plan), Blocks.AIR::defaultBlockState);
		for (int x : new int[]{3, 7}) {
			for (int z : new int[]{4, 8}) {
				plan.box(x, 1, z, x, legs, z, RuinPlans::girder);
			}
		}
		for (int y = 4; y < legs; y += 4) {
			plan.walls(3, y, 4, 7, y, 8, Blocks.IRON_BARS::defaultBlockState);
		}
		plan.box(5, 1, 6, 5, legs, 6, LogisticsContent.MINING_PIPE);
		int top = legs + pick(plan, 5, 7);
		plan.tube(5, 6, legs, legs, y -> radius, 9, () -> plating(plan), Blocks.AIR::defaultBlockState);
		plan.tube(5, 6, legs + 1, top, y -> radius, 1.1, () -> mix(plan, Blocks.CUT_COPPER.weathering().weathered(), RuinContent.RUSTY_PLATING),
			Blocks.AIR::defaultBlockState);
		plan.tube(5, 6, top + 1, top + 4, y -> radius - (y - top) * 1.1 + 0.8, 9, () -> plating(plan), Blocks.AIR::defaultBlockState);
		return plot(plan, 5, wear(plan) / 2);
	}

	static Plan substation(long seed) {
		Plan plan = new Plan(11, 14, 12, seed);
		plan.box(0, 0, 0, 10, 0, 11, () -> mix(plan, Blocks.GRAVEL, Blocks.SMOOTH_STONE, Blocks.COARSE_DIRT));
		plan.walls(0, 1, 1, 10, 2, 11, () -> plan.patch() > 0.55 ? Blocks.AIR.defaultBlockState() : Blocks.IRON_BARS.defaultBlockState());
		plan.box(4, 1, 1, 6, 2, 1, Blocks.AIR);
		for (int x = 2; x <= 8; x += 3) {
			int z = pick(plan, 4, 6);
			int high = pick(plan, 1, 3);
			plan.box(x, 1, z, x + plan.random.nextInt(2), high, z + 1, RuinContent.DERELICT_MACHINE);
			plan.set(x, high + 1, z, Blocks.LIGHTNING_ROD.weathering().weathered());
			plan.set(x, high + 1, z + 1, Blocks.LIGHTNING_ROD.weathering().weathered());
		}
		int left = pick(plan, 1, 3);
		int right = pick(plan, 7, 9);
		int high = pick(plan, 7, 11);
		plan.box(left, 1, 9, left, high, 9, RuinPlans::girder);
		plan.box(right, 1, 9, right, high + pick(plan, -1, 1), 9, RuinPlans::girder);
		plan.box(left - 1, high, 9, right + 1, high, 9, RuinPlans::girder);
		for (int x = left + 1; x < right; x += 2) {
			plan.box(x, high - 1 - plan.random.nextInt(5), 9, x, high - 1, 9, Blocks.IRON_CHAIN);
		}
		if (plan.random.nextBoolean()) {
			plan.barrel(5, 1, 9, RuinKind.LOST_TOWN.loot());
		}
		plan.keep(left - 1, 1, 9, right + 1, high + 1, 9);
		plan.trees = false;
		return plot(plan, 5, 0.1);
	}

	/** Goods nobody came for, and sometimes a crane. */
	static Plan yard(long seed) {
		Plan plan = new Plan(11, 15, 13, seed);
		plan.box(0, 0, 0, 10, 0, 12, () -> road(plan));
		DyeColor[] paint = {DyeColor.BLUE, DyeColor.RED, DyeColor.GREEN, DyeColor.YELLOW, DyeColor.BROWN, DyeColor.CYAN};
		int ground = 0;
		for (int i = pick(plan, 2, 4); i > 0; i--) {
			Block colour = Blocks.DYED_TERRACOTTA.pick(paint[plan.random.nextInt(paint.length)]);
			boolean along = plan.random.nextBoolean();
			int w = along ? 6 : 3;
			int d = along ? 3 : 6;
			int x = plan.random.nextInt(11 - w);
			int z = 3 + plan.random.nextInt(9 - d);
			int y = 1;
			while (plan.solid(x + w / 2, y, z + d / 2)) {
				y += 3;
			}
			plan.box(x, y, z, x + w, y + 2, z + d, () -> mix(plan, colour, colour, RuinContent.RUSTY_PLATING));
			plan.box(x + 1, y, z + 1, x + w - 1, y + 1, z + d - 1, Blocks.AIR);
			plan.box(x + (along ? 0 : 1), y, z + (along ? 1 : 0), x + (along ? 0 : w - 1), y + 1, z + (along ? d - 1 : 0), Blocks.AIR);
			if (ground++ == 0) {
				plan.barrel(x + w - 1, 1, z + d - 1, RuinKind.LOST_TOWN.loot());
			}
		}
		if (plan.random.nextBoolean()) {
			int x = pick(plan, 3, 7);
			plan.box(x, 1, 7, x, 12, 7, RuinPlans::girder);
			plan.box(x, 12, 1, x, 12, 10, RuinPlans::girder);
			plan.box(x, pick(plan, 4, 9), 2, x, 11, 2, Blocks.IRON_CHAIN);
		}
		return plot(plan, 5, 0.3);
	}

	// --- Works up to 33 blocks wide ------------------------------------------------------------------------------

	static Plan factory(long seed) {
		Plan plan = new Plan(29, 32, 22, seed);
		int x0 = pick(plan, 1, 5);
		int x1 = x0 + pick(plan, 14, 18);
		int front = pick(plan, 2, 4);
		int back = front + pick(plan, 10, 13);
		int high = pick(plan, 6, 8);
		Building hall = new Building(plan, () -> brick(plan), plan.random.nextBoolean() ? Blocks.BRICKS : Blocks.STONE_BRICKS, RuinContent.RUSTY_PLATING);
		hall.add(x0, front, x1, back, 1, high, pick(plan, Roof.SAW, Roof.SAW, Roof.ARCH));
		boolean right = plan.random.nextBoolean();
		hall.add(right ? x1 : x0 + 2, right ? front + 2 : back, right ? Math.min(27, x1 + pick(plan, 5, 8)) : x0 + pick(plan, 8, 12),
			right ? front + pick(plan, 7, 9) : 20, pick(plan, 2, 3), 4, pick(plan, Roof.GABLE, Roof.FLAT));
		hall.draw(() -> stone(plan));
		hall.door(x0 + 8, 4, 4, () -> road(plan));
		for (int z = front + 3; z < back - 1; z += pick(plan, 4, 5)) {
			int shift = plan.random.nextInt(3);
			for (int x = x0 + 2 + shift; x <= x1 - 3 + shift - 2; x++) {
				int part = (x + z) % 5;
				if (plan.random.nextInt(7) > 0) {
					plan.set(x, 1, z, part == 3 ? () -> RuinContent.DERELICT_MACHINE.defaultBlockState() : () -> plating(plan));
				}
				if (part == 3) {
					plan.set(x, 2, z, RuinContent.DERELICT_MACHINE);
				} else if (part == 1 && plan.random.nextBoolean()) {
					plan.box(x, pick(plan, 3, 5), z, x, high, z, Blocks.IRON_CHAIN);
				}
			}
		}
		plan.chest(x1 - 1, 1, front + 1, Direction.WEST, RuinKind.FACTORY.loot());
		barrel(plan, hall);
		int cx = right ? x0 + 3 : x1 + 4;
		int cz = right ? back + 3 : front + pick(plan, 3, 8);
		chimney(plan, cx, Math.min(19, cz), pick(plan, 17, 28));
		plan.collapse(pick(plan, x0, x1), high + 1, pick(plan, front, back), 2 + plan.random.nextDouble() * 3, 0);
		return plot(plan, x0 + 8, wear(plan) * 0.8);
	}

	/** A round, tapering stack with rusty hoops. */
	private static void chimney(Plan plan, double cx, double cz, int height) {
		plan.tube(cx, cz, 0, height, y -> 2.7 - 1.1 * y / height + (y == height ? 0.5 : 0), 1.2,
			() -> brick(plan), Blocks.AIR::defaultBlockState);
		for (int y = 5; y < height; y += 6) {
			int hoop = y;
			plan.tube(cx, cz, y, y, h -> 2.9 - 1.1 * hoop / height, 1.2, () -> plating(plan), Blocks.AIR::defaultBlockState);
		}
	}

	/** A cooling tower and the turbine hall next to it. */
	static Plan powerPlant(long seed) {
		Plan plan = new Plan(35, 44, 28, seed);
		int high = pick(plan, 26, 41);
		double foot = 10.5 + plan.random.nextDouble() * 1.5;
		double waist = foot * (0.60 + plan.random.nextDouble() * 0.08);
		plan.box(0, 0, 0, 34, 0, 27, () -> mix(plan, Blocks.GRAVEL, Blocks.SMOOTH_STONE, Blocks.ANDESITE, Blocks.COARSE_DIRT));
		plan.tube(12, 15, 1, high, y -> {
			double t = (y - high * 0.72) / (high * 0.72);
			return waist + (foot - waist) * t * t * (t > 0 ? 3 : 1);
		}, 1.3, () -> {
			int[] at = plan.at();
			if (at[1] <= 3 && (at[0] + at[2]) % 3 != 0) {
				return Blocks.AIR.defaultBlockState();
			}
			return at[1] % 9 == 0 ? mix(plan, Blocks.CONCRETE.pick(DyeColor.RED), Blocks.DYED_TERRACOTTA.pick(DyeColor.RED))
				: mix(plan, Blocks.CONCRETE.pick(DyeColor.LIGHT_GRAY), Blocks.CONCRETE.pick(DyeColor.LIGHT_GRAY), Blocks.ANDESITE, Blocks.STONE);
		}, Blocks.AIR::defaultBlockState);
		plan.tube(12, 15, 0, 0, y -> foot - 2, 9, () -> Blocks.WATER.defaultBlockState(), Blocks.WATER::defaultBlockState);

		Building hall = new Building(plan, () -> brick(plan), Blocks.STONE_BRICKS, RuinContent.RUSTY_PLATING);
		int front = pick(plan, 2, 5);
		int storey = pick(plan, 7, 10);
		hall.add(25, front, 34, pick(plan, 20, 26), 1, storey, pick(plan, Roof.FLAT, Roof.GABLE));
		hall.draw(() -> stone(plan));
		plan.box(28, 1, front, 31, 4, front, Blocks.AIR);
		for (int z = front + 3; z <= 17; z += 6) {
			plan.tube(29.5, z + 2, 1, 3, y -> y == 2 ? 2.4 : 2, 9, () -> plating(plan), Blocks.AIR::defaultBlockState);
			plan.box(29, 2, z, 30, 2, z + 4, RuinContent.DERELICT_MACHINE);
		}
		plan.chest(33, 1, front + 1, Direction.WEST, RuinKind.BUNKER.loot());
		barrel(plan, hall);
		plan.spawner(33, 1, 13, "minecraft:zombie");
		plan.collapse(pick(plan, 4, 20), high, pick(plan, 7, 24), 3 + plan.random.nextDouble() * 8, 0);
		return plot(plan, 17, wear(plan) * 0.5);
	}

	/** Blast furnaces of different ages, their stack and a gantry crane. */
	static Plan steelworks(long seed) {
		Plan plan = new Plan(33, 34, 27, seed);
		plan.box(0, 0, 0, 32, 0, 26, () -> mix(plan, Blocks.GRAVEL, Blocks.BLACKSTONE, Blocks.COBBLESTONE, Blocks.COARSE_DIRT));
		int count = pick(plan, 2, 3);
		int before = -1;
		for (int i = 0; i < count; i++) {
			int cx = count == 2 ? 8 + 16 * i : 6 + 10 * i;
			int cz = pick(plan, 17, 20);
			int high = pick(plan, 13, 25);
			double foot = 3.8 + plan.random.nextDouble() * 1.2;
			plan.tube(cx, cz, 1, high, y -> foot * (y < 4 ? 1 : y < high * 0.6 ? 1.08 - 0.03 * (y - 4) : 0.62), 1.2,
				() -> plan.at()[1] % 5 == 0 ? plating(plan) : brick(plan),
				() -> plan.at()[1] == 1 ? Blocks.MAGMA_BLOCK.defaultBlockState() : plan.at()[1] < 4 ? mix(plan, Blocks.BASALT, Blocks.BLACKSTONE, Blocks.AIR)
					: Blocks.AIR.defaultBlockState());
			plan.box(cx, 1, cz - 6, cx, 2, cz - 3, Blocks.AIR);
			int bend = plan.random.nextInt(3) - 1;
			for (int z = 9; z < cz - 3; z++) {
				int x = cx + (z < 12 ? bend : 0);
				plan.set(x, 0, z, () -> mix(plan, Blocks.BASALT, Blocks.MAGMA_BLOCK, Blocks.BLACKSTONE));
			}
			if (before >= 0) {
				int pipe = Math.min(high, before) - 2;
				plan.box(cx - (count == 2 ? 15 : 9), pipe, cz, cx - 2, pipe + 1, cz, () -> plating(plan));
			}
			before = high;
		}
		chimney(plan, 29, 23, pick(plan, 20, 31));
		int crane = pick(plan, 8, 12);
		int hook = pick(plan, 8, 24);
		for (int x : new int[]{2, 30}) {
			plan.box(x, 1, 4, x, crane, 4, RuinPlans::girder);
			plan.box(x, 1, 10, x, crane, 10, RuinPlans::girder);
			plan.box(x, crane + 1, 3, x, crane + 1, 11, RuinPlans::girder);
		}
		plan.box(2, crane + 2, 6, 30, crane + 2, 8, RuinPlans::girder);
		plan.box(hook, pick(plan, 4, crane - 1), 7, hook, crane + 1, 7, Blocks.IRON_CHAIN);
		for (int i = pick(plan, 2, 4); i > 0; i--) {
			int x = pick(plan, 4, 27);
			int z = pick(plan, 3, 10);
			plan.box(x, 1, z, x + plan.random.nextInt(3), 1 + plan.random.nextInt(2), z + plan.random.nextInt(2), RuinContent.DERELICT_MACHINE);
		}
		plan.chest(20, 1, 12, Direction.NORTH, RuinKind.FACTORY.loot());
		plan.barrel(13, 1, 12, RuinKind.LOST_TOWN.loot());
		return plot(plan, 15, wear(plan) * 0.6);
	}

	/** A train shed; the last train never left. */
	static Plan depot(long seed) {
		Plan plan = new Plan(33, 15, 21, seed);
		plan.box(0, 0, 0, 32, 0, 20, () -> mix(plan, Blocks.GRAVEL, Blocks.GRAVEL, Blocks.COBBLESTONE, Blocks.COARSE_DIRT));
		int x0 = pick(plan, 0, 8);
		int x1 = pick(plan, 25, 32);
		int high = pick(plan, 5, 7);
		for (int x = x0; x <= x1; x += 6) {
			plan.box(x, 1, 3, x, high, 3, () -> brick(plan));
			plan.box(x, 1, 18, x, high, 18, () -> brick(plan));
		}
		for (int z = 3; z <= 18; z++) {
			int y = high + (int) Math.round(5 * Math.sin((z - 3) / 15.0 * Math.PI));
			for (int x = x0; x <= x1; x++) {
				boolean rib = (x - x0) % 6 == 0;
				int at = x;
				plan.set(x, y, z, () -> rib ? RuinContent.RUSTY_PLATING.defaultBlockState()
					: (at - x0) % 6 == 3 ? Blocks.GLASS.defaultBlockState() : plating(plan));
				if (rib || z == 3 || z == 18) {
					plan.set(x, Math.max(1, y - 1), z, RuinContent.RUSTY_PLATING);
				}
			}
		}
		for (int z : new int[]{7, 14}) {
			for (int x = 0; x <= 32; x++) {
				if (plan.random.nextInt(7) > 0) {
					plan.set(x, 1, z, Blocks.RAIL.defaultBlockState()
						.setValue(net.minecraft.world.level.block.RailBlock.SHAPE, net.minecraft.world.level.block.state.properties.RailShape.EAST_WEST));
				}
			}
		}
		boolean near = plan.random.nextBoolean();
		int z = near ? 7 : 14;
		int x = pick(plan, 0, 6);
		Block black = Blocks.CONCRETE.pick(plan.random.nextBoolean() ? DyeColor.BLACK : DyeColor.GREEN);
		plan.box(x, 1, z - 1, x + 10, 1, z + 1, RuinContent.RUSTY_PLATING);
		plan.box(x + 1, 2, z - 1, x + 7, 3, z + 1, () -> mix(plan, black, black, RuinContent.RUSTY_PLATING));
		plan.set(x, 2, z, RedstoneContent.LAMPS.get(DyeColor.YELLOW));
		plan.box(x + 2, 4, z, x + 2, 5, z, black);
		plan.set(x + 5, 4, z, Blocks.CUT_COPPER.weathering().weathered());
		plan.box(x + 8, 2, z - 1, x + 10, 4, z + 1, Blocks.CONCRETE.pick(DyeColor.RED));
		plan.box(x + 9, 2, z, x + 10, 3, z, Blocks.AIR);
		plan.set(x + 9, 3, z - 1, Blocks.GLASS);
		plan.set(x + 9, 3, z + 1, Blocks.GLASS);
		plan.box(x + 8, 5, z - 1, x + 10, 5, z + 1, () -> plating(plan));
		int wagon = x + 12;
		for (int i = 0; wagon + 6 <= 32; i++, wagon += 8) {
			int at = wagon;
			int track = plan.random.nextInt(4) == 0 ? 21 - z : z;
			plan.box(at, 1, track - 1, at + 6, 1, track + 1, RuinContent.RUSTY_PLATING);
			plan.walls(at, 2, track - 1, at + 6, 2, track + 1, Blocks.SPRUCE_PLANKS::defaultBlockState);
			plan.box(at + 1, 2, track, at + 5, 2, track, () -> mix(plan, Blocks.GRAVEL, Blocks.COAL_ORE, Blocks.COBBLESTONE, Blocks.RAW_IRON_BLOCK));
			if (i == 0) {
				plan.chest(at + 3, 2, track, Direction.NORTH, RuinKind.FACTORY.loot());
			}
		}
		plan.barrel(30, 1, 11, RuinKind.LOST_TOWN.loot());
		plan.collapse(plan.random.nextInt(33), high + 4, plan.random.nextInt(21), 2 + plan.random.nextDouble() * 4, 0);
		return plot(plan, 16, wear(plan) * 0.7);
	}
}

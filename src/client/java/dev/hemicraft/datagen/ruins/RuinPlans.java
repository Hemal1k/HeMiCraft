package dev.hemicraft.datagen.ruins;

import dev.hemicraft.logistics.LogisticsContent;
import dev.hemicraft.logistics.oil.OilContent;
import dev.hemicraft.redstone.RedstoneContent;
import dev.hemicraft.worldgen.RuinContent;
import dev.hemicraft.worldgen.RuinKind;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;

/** The buildings of ADR-0042. Every variant is the same building, decayed in its own way. */
final class RuinPlans {
	private RuinPlans() {
	}

	static Plan draw(RuinKind kind, int variant) {
		long seed = kind.ordinal() * 31L + variant * 7919L + 5;
		return switch (kind) {
			case FACTORY -> TownPlans.factory(seed);
			case OIL_RIG -> oilRig(seed);
			case WIND_STATION -> windStation(seed);
			case BUNKER -> bunker(seed);
			case LOST_TOWN -> TownPlans.square(seed, variant);
		};
	}

	/** One of {@code blocks}, in patches; the first one is as common as all others together. */
	static BlockState mix(Plan plan, Block... blocks) {
		double patch = plan.patch();
		return blocks[patch < 0.52 ? 0 : Math.min(blocks.length - 1, (int) (1 + (patch - 0.52) / 0.3 * (blocks.length - 1)))].defaultBlockState();
	}

	static BlockState brick(Plan plan) {
		return plan.patch() > 0.7 ? mix(plan, Blocks.GRANITE, Blocks.GRANITE, Blocks.MUD_BRICKS) : Blocks.BRICKS.defaultBlockState();
	}

	static BlockState plating(Plan plan) {
		// rusted steel; the odd patch of iron that kept its paint
		return plan.patch() > 0.85 ? Blocks.IRON_BLOCK.defaultBlockState() : RuinContent.RUSTY_PLATING.defaultBlockState();
	}

	static BlockState oldStone(Plan plan) {
		return mix(plan, Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.COBBLESTONE);
	}

	// --- Oil rig: a land drilling rig ----------------------------------------------------------------------------

	/** A lattice leg or girder of the derrick. */
	static BlockState girder() {
		return LogisticsContent.FRAME.defaultBlockState();
	}

	/**
	 * A land drilling rig as it was left: a lattice derrick on a raised drill floor, the crown block on top, the travelling
	 * block hanging from its line, the drill string going down through the rotary table into the oil, the drawworks beside
	 * it, a doghouse (the driller's hut) on the floor, mud tanks on the ground and stairs up.
	 */
	private static Plan oilRig(long seed) {
		Plan plan = new Plan(17, 27, 15, seed);
		// the pad: gravel and cobbles, a slab track to the stairs, the oil lying where the well was left open
		plan.box(0, 0, 0, 16, 0, 14, () -> mix(plan, Blocks.GRAVEL, Blocks.COARSE_DIRT, Blocks.COBBLESTONE));
		plan.box(6, 0, 6, 8, 0, 8, () -> OilContent.OIL.source().defaultFluidState().createLegacyBlock());
		plan.box(0, 1, 0, 16, 26, 14, Blocks.AIR);
		// substructure: four legs with cross girders under the drill floor
		for (int x : new int[]{3, 11}) {
			for (int z : new int[]{3, 11}) {
				plan.box(x, 1, z, x, 3, z, LogisticsContent.FRAME);
			}
		}
		plan.walls(3, 2, 3, 11, 2, 11, RuinPlans::girder);
		// the drill floor with the rotary table in the middle
		plan.box(3, 4, 3, 11, 4, 11, () -> Aging.shape(Blocks.SPRUCE_PLANKS, "slab").defaultBlockState()
			.setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP));
		plan.box(6, 4, 6, 8, 4, 8, RuinContent.RUSTY_PLATING);
		plan.set(7, 4, 7, LogisticsContent.MINING_PIPE);
		// the derrick: four legs leaning in from the corners of the floor, a girt every four blocks
		for (int y = 5; y <= 23; y++) {
			int in = (y - 5) * 3 / 18;
			int low = 3 + in;
			int high = 11 - in;
			for (int x : new int[]{low, high}) {
				for (int z : new int[]{low, high}) {
					plan.set(x, y, z, girder());
				}
			}
			if (y % 4 == 1) {
				plan.walls(low, y, low, high, y, high, () -> plan.random.nextInt(6) == 0 ? Blocks.AIR.defaultBlockState() : girder());
			}
		}
		// the monkey board, where the derrickman stood, and the crown block
		plan.box(5, 17, 2, 9, 17, 3, () -> Aging.shape(Blocks.SPRUCE_PLANKS, "slab").defaultBlockState());
		plan.box(5, 24, 5, 9, 24, 9, () -> plating(plan));
		plan.box(6, 25, 6, 8, 25, 8, RuinContent.RUSTY_PLATING);
		plan.set(7, 24, 7, RuinContent.DERELICT_MACHINE);
		// the travelling block on its line, and the drill string down into the well
		plan.box(7, 13, 7, 7, 23, 7, Blocks.IRON_CHAIN);
		plan.set(7, 12, 7, Blocks.ANVIL);
		plan.box(7, 5, 7, 7, 11, 7, LogisticsContent.MINING_PIPE);
		plan.box(7, 1, 7, 7, 3, 7, LogisticsContent.MINING_PIPE);
		// drawworks and the driller's hut on the floor
		plan.box(4, 5, 9, 5, 6, 10, RuinContent.DERELICT_MACHINE);
		plan.box(9, 5, 9, 11, 7, 11, () -> plating(plan));
		plan.box(10, 5, 10, 10, 6, 10, Blocks.AIR);
		plan.set(9, 6, 10, Blocks.GLASS_PANE);
		plan.box(10, 5, 9, 10, 6, 9, Blocks.AIR);
		plan.chest(10, 5, 10, Direction.NORTH, RuinKind.OIL_RIG.loot());
		// stairs from the ground up to the floor on the east side
		for (int step = 0; step < 4; step++) {
			plan.set(12, 1 + step, 7 - step, Aging.shape(Blocks.SPRUCE_PLANKS, "stairs").defaultBlockState()
				.setValue(net.minecraft.world.level.block.StairBlock.FACING, Direction.NORTH));
		}
		// mud tanks and a pipe to them, a rack of drill pipe and barrels on the pad
		plan.box(14, 1, 2, 15, 3, 3, LogisticsContent.TANK);
		plan.box(14, 1, 5, 15, 3, 6, LogisticsContent.TANK);
		plan.box(12, 1, 2, 13, 1, 2, LogisticsContent.MINING_PIPE);
		plan.box(1, 1, 12, 5, 1, 13, () -> Aging.shape(Blocks.STRIPPED_SPRUCE_LOG, "slab") == Blocks.AIR
			? Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, Direction.Axis.X)
			: Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
		plan.box(1, 2, 12, 5, 2, 13, LogisticsContent.MINING_PIPE);
		plan.barrel(1, 1, 2, RuinKind.OIL_RIG.loot());
		plan.set(1, 1, 3, Blocks.BARREL);
		plan.set(2, 1, 2, Blocks.BARREL);
		// the steel stands; the wood and sheet around it have weathered
		plan.keep(3, 1, 3, 11, 25, 11);
		plan.trees = false;
		Aging.age(plan, 0, 12);
		return plan;
	}

	// --- Wind station: an early wind-electric plant ------------------------------------------------------------

	/**
	 * A wind-electric station of the kind that charged batteries before the grid came: a lattice tower with a platform, a
	 * generator in a housing on top with a three-bladed wooden rotor in front and a tail vane behind, and a small brick hut
	 * with the battery room at the foot of the tower.
	 */
	private static Plan windStation(long seed) {
		Plan plan = new Plan(17, 27, 17, seed);
		int cx = 8;
		int cz = 8;
		plan.box(0, 0, 0, 16, 0, 16, () -> mix(plan, Blocks.GRASS_BLOCK, Blocks.COARSE_DIRT, Blocks.GRAVEL));
		plan.box(0, 1, 0, 16, 26, 16, Blocks.AIR);
		// concrete footings and the tower
		for (int y = 1; y <= 18; y++) {
			int in = (y - 1) * 2 / 17;
			int low = 6 + in;
			int high = 10 - in;
			for (int x : new int[]{low, high}) {
				for (int z : new int[]{low, high}) {
					plan.set(x, y, z, girder());
					if (y == 1) {
						plan.set(x, 0, z, concrete(plan));
					}
				}
			}
			if (y % 4 == 0) {
				plan.walls(low, y, low, high, y, high, RuinPlans::girder);
			}
		}
		// the platform with a railing, and the generator housing with its tail
		plan.box(6, 19, 6, 10, 19, 10, () -> Aging.shape(Blocks.SPRUCE_PLANKS, "slab").defaultBlockState());
		plan.walls(6, 20, 6, 10, 20, 10, Blocks.IRON_BARS::defaultBlockState);
		plan.box(7, 20, 6, 9, 20, 6, Blocks.AIR);
		plan.set(cx, 21, cz - 2, RuinContent.DERELICT_MACHINE);
		plan.set(cx, 21, cz - 1, RuinContent.DERELICT_MACHINE);
		plan.set(cx, 21, cz, RuinContent.RUSTY_PLATING);
		plan.box(cx, 21, cz + 1, cx, 21, cz + 4, () -> Aging.shape(RuinContent.RUSTY_PLATING, "slab").defaultBlockState());
		plan.box(cx, 21, cz + 5, cx, 23, cz + 6, RuinContent.RUSTY_PLATING);
		// the hub and three wooden blades, one of them broken off
		int hubY = 21;
		int hubZ = cz - 3;
		plan.set(cx, hubY, hubZ, Blocks.IRON_BLOCK);
		int broken = plan.random.nextInt(3);
		for (int blade = 0; blade < 3; blade++) {
			double angle = Math.PI / 2 + blade * 2 * Math.PI / 3 + plan.random.nextDouble() * 0.3;
			int length = blade == broken ? 1 : 5;
			for (int i = 1; i <= length; i++) {
				int x = cx + (int) Math.round(Math.cos(angle) * i);
				int y = hubY + (int) Math.round(Math.sin(angle) * i);
				if (plan.inside(x, y, hubZ) && y > 0) {
					plan.set(x, y, hubZ, Blocks.STRIPPED_BIRCH_WOOD);
				}
			}
		}
		// the broken blade lies on the ground
		for (int i = 0; i < 5; i++) {
			plan.set(2 + i, 1, 2 + i / 2, Blocks.STRIPPED_BIRCH_WOOD);
		}
		// the battery hut at the foot of the tower
		plan.box(11, 1, 11, 16, 4, 16, () -> brick(plan));
		plan.box(12, 1, 12, 15, 3, 15, Blocks.AIR);
		plan.box(11, 5, 11, 16, 5, 16, () -> Aging.shape(RuinContent.RUSTY_PLATING, "slab").defaultBlockState());
		plan.box(13, 1, 11, 13, 2, 11, Blocks.AIR);
		plan.set(16, 2, 13, Blocks.GLASS_PANE);
		plan.box(15, 1, 12, 15, 2, 15, RuinContent.DERELICT_MACHINE);
		plan.set(12, 1, 15, Blocks.BARREL);
		plan.chest(12, 1, 14, Direction.EAST, RuinKind.WIND_STATION.loot());
		// the line from the generator down the tower to the hut
		plan.box(cx, 1, cz, cx, 18, cz, Blocks.IRON_CHAIN);
		plan.keep(0, 1, 0, 10, 26, 16);
		plan.keep(cx, 1, 0, 16, 26, 10);
		plan.trees = false;
		Aging.age(plan, 0.2, 13);
		plan.vines(9);
		return plan;
	}

	// --- Bunker: a hut, a shaft, a control room and a dead reactor -----------------------------------------------

	static BlockState concrete(Plan plan) {
		return mix(plan, Blocks.CONCRETE.pick(DyeColor.GRAY), Blocks.CONCRETE.pick(DyeColor.GRAY), Blocks.CONCRETE.pick(DyeColor.LIGHT_GRAY),
			Blocks.DEEPSLATE_TILES, Blocks.CRACKED_DEEPSLATE_TILES);
	}

	private static Plan bunker(long seed) {
		int ground = -RuinKind.BUNKER.bottom;
		Plan plan = new Plan(26, ground + 9, 15, seed);
		plan.box(0, 0, 0, 25, 8, 14, () -> concrete(plan));
		plan.box(1, 1, 1, 24, 7, 13, Blocks.AIR);
		plan.box(14, 1, 1, 14, 7, 13, () -> concrete(plan));
		plan.box(14, 1, 7, 14, 3, 8, Blocks.AIR);
		plan.box(14, 3, 3, 14, 4, 5, Blocks.GLASS);
		plan.box(14, 3, 10, 14, 4, 12, Blocks.GLASS);

		// the way in is in the middle, where the height of the ground is measured
		plan.box(9, 9, 5, 13, ground + 1, 9, () -> concrete(plan));
		plan.walls(9, ground + 1, 5, 13, ground + 3, 9, () -> concrete(plan));
		plan.box(10, 8, 6, 12, ground + 3, 8, Blocks.AIR);
		plan.box(9, ground + 4, 5, 13, ground + 4, 9, () -> plating(plan));
		plan.box(11, ground + 1, 9, 11, ground + 2, 9, Blocks.AIR);
		plan.box(10, ground, 7, 12, ground, 8, RuinContent.RUSTY_PLATING);
		for (int y = 1; y <= ground + 1; y++) {
			plan.set(11, y, 5, concrete(plan));
			plan.set(11, y, 6, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
		}
		// a radio mast on the blockhouse and two mushroom vents for the air plant below
		plan.box(12, ground + 5, 6, 12, ground + 7, 6, Blocks.IRON_BARS);
		plan.set(12, ground + 8, 6, Blocks.IRON_CHAIN);
		for (int x : new int[]{3, 22}) {
			plan.box(x, 9, 2, x, ground + 2, 2, LogisticsContent.MINING_PIPE);
			plan.set(x, 8, 2, LogisticsContent.MINING_PIPE);
			plan.set(x, ground + 3, 2, Aging.shape(RuinContent.RUSTY_PLATING, "slab"));
		}

		BlockState light = RedstoneContent.LAMPS.get(DyeColor.RED).defaultBlockState();
		plan.set(5, 8, 10, light);
		plan.set(5, 8, 4, light);
		plan.set(16, 8, 4, light);
		plan.set(22, 8, 10, light);
		// relay cabinets along the walls, and the operators' desks under the windows into the reactor hall
		for (int x = 6; x <= 12; x += 2) {
			plan.box(x, 1, 13, x, 3, 13, RuinContent.DERELICT_MACHINE);
		}
		plan.box(2, 1, 1, 5, 2, 1, RuinContent.DERELICT_MACHINE);
		for (int z : new int[]{3, 10}) {
			plan.box(13, 1, z, 13, 1, z + 2, Blocks.POLISHED_BLACKSTONE);
			for (int dz = 0; dz < 3; dz++) {
				plan.set(13, 2, z + dz, dz == 1 ? RedstoneContent.LAMPS.get(DyeColor.YELLOW).defaultBlockState() : Blocks.POLISHED_BLACKSTONE_SLAB.defaultBlockState());
			}
		}
		plan.chest(1, 1, 13, Direction.EAST, RuinKind.BUNKER.loot());
		plan.barrel(1, 1, 1, RuinKind.BUNKER.loot());

		// the research reactor: a core inside a thick concrete shield, the control rod drives on the deck above it
		plan.box(16, 1, 4, 22, 4, 10, () -> mix(plan, Blocks.POLISHED_DEEPSLATE, Blocks.POLISHED_DEEPSLATE, Blocks.DEEPSLATE_TILES));
		for (int x : new int[]{16, 22}) {
			for (int z : new int[]{4, 10}) {
				plan.box(x, 1, z, x, 4, z, Blocks.AIR);
			}
		}
		plan.box(18, 1, 6, 20, 3, 8, RuinContent.RUSTY_PLATING);
		plan.box(17, 5, 5, 21, 5, 9, () -> Blocks.POLISHED_DEEPSLATE_SLAB.defaultBlockState());
		plan.set(19, 5, 7, RuinContent.DERELICT_MACHINE);
		for (int x = 18; x <= 20; x += 2) {
			for (int z = 6; z <= 8; z += 2) {
				plan.box(x, 5, z, x, 6, z, Blocks.IRON_BARS);
			}
		}
		// primary coolant loop out to the heat exchanger in the corner
		plan.box(23, 2, 5, 24, 2, 5, LogisticsContent.MINING_PIPE);
		plan.box(23, 1, 2, 24, 3, 3, LogisticsContent.TANK);
		plan.chest(24, 1, 7, Direction.WEST, RuinKind.BUNKER.loot());
		plan.spawner(18, 1, 12, "minecraft:zombie");
		plan.collapse(21, 4, 9, 2.6, 0);
		plan.set(23, 6, 12, Blocks.COBWEB);
		plan.set(2, 6, 12, Blocks.COBWEB);
		LabPlans.door(plan, 0, 1, 7, Direction.WEST, RuinPieces.PASSAGE, 2);
		LabPlans.door(plan, 4, 1, 14, Direction.SOUTH, RuinPieces.PASSAGE, 2);
		return plan;
	}
}

package dev.hemicraft.datagen.ruins;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

/** What a century without people does to a building. */
final class Aging {
	/** Blocks without stairs of their own crumble into something of the same colour. */
	private static final Map<Block, Block> CRUMBS = Map.of(Blocks.CONCRETE.pick(DyeColor.GRAY), Blocks.DEEPSLATE_TILES,
		Blocks.CONCRETE.pick(DyeColor.LIGHT_GRAY), Blocks.ANDESITE, Blocks.CRACKED_DEEPSLATE_TILES, Blocks.DEEPSLATE_TILES,
		Blocks.CRACKED_STONE_BRICKS, Blocks.STONE_BRICKS);

	private Aging() {
	}

	/** The stairs, slab or wall belonging to a full block, or air. */
	static Block shape(Block block, String shape) {
		Identifier id = BuiltInRegistries.BLOCK.getKey(CRUMBS.getOrDefault(block, block));
		String name = id.getPath().replace("_planks", "");
		for (String stem : new String[]{name, name.endsWith("s") ? name.substring(0, name.length() - 1) : name}) {
			Block found = BuiltInRegistries.BLOCK.getValue(id.withPath(stem + "_" + shape));
			if (found != Blocks.AIR) {
				return found;
			}
		}
		return Blocks.AIR;
	}

	/** The whole treatment; {@code wear} from 0 to 1. Plots keep a way in at {@code door}. */
	static void age(Plan plan, double wear, int door) {
		erode(plan, wear);
		settle(plan);
		crumble(plan, wear);
		fray(plan, door);
		overgrow(plan, wear);
	}

	/** Eats holes in walls and roofs, larger ones higher up. */
	private static void erode(Plan plan, double wear) {
		plan.forEach((x, y, z) -> {
			if (y < 2 || !plan.solid(x, y, z) || plan.fixed(x, y, z) || plan.fixed(x, y + 1, z)) {
				return;
			}
			double bite = plan.noise(x / 3.6, y / 3.6, z / 3.6, 7) + 0.10 * y / plan.height;
			if (bite > 0.90 - 0.22 * wear) {
				plan.set(x, y, z, Blocks.AIR);
			}
		});
	}

	/** Removes what no longer hangs together with the ground. */
	static void settle(Plan plan) {
		boolean[][][] held = new boolean[plan.width][plan.height][plan.depth];
		Deque<int[]> open = new ArrayDeque<>();
		for (int x = 0; x < plan.width; x++) {
			for (int z = 0; z < plan.depth; z++) {
				for (int y = 0; y < 2; y++) {
					if (plan.solid(x, y, z) && !held[x][y][z]) {
						held[x][y][z] = true;
						open.add(new int[]{x, y, z});
					}
				}
			}
		}
		// whatever is kept holds up what hangs on it
		plan.forEach((x, y, z) -> {
			if (plan.fixed(x, y, z) && plan.solid(x, y, z) && !held[x][y][z]) {
				held[x][y][z] = true;
				open.add(new int[]{x, y, z});
			}
		});
		while (!open.isEmpty()) {
			int[] at = open.poll();
			for (Direction side : Direction.values()) {
				int x = at[0] + side.getStepX();
				int y = at[1] + side.getStepY();
				int z = at[2] + side.getStepZ();
				if (plan.solid(x, y, z) && !held[x][y][z]) {
					held[x][y][z] = true;
					open.add(new int[]{x, y, z});
				}
			}
		}
		plan.forEach((x, y, z) -> {
			if (plan.solid(x, y, z) && !held[x][y][z]) {
				plan.set(x, y, z, Blocks.AIR);
			}
		});
	}

	/** Turns bare upper edges into stairs and slabs. */
	private static void crumble(Plan plan, double wear) {
		plan.forEach((x, y, z) -> {
			BlockState state = plan.get(x, y, z);
			if (y < 1 || !plan.solid(x, y, z) || plan.fixed(x, y, z) || plan.solid(x, y + 1, z) || !state.isSolidRender()
					|| plan.random.nextDouble() > 0.35 + wear * 0.4) {
				return;
			}
			Direction back = null;
			int free = 0;
			for (Direction side : Direction.Plane.HORIZONTAL) {
				if (plan.solid(x + side.getStepX(), y, z + side.getStepZ())) {
					back = plan.solid(x - side.getStepX(), y, z - side.getStepZ()) ? back : side;
				} else {
					free++;
				}
			}
			if (free == 0) {
				return;
			}
			Block stairs = shape(state.getBlock(), "stairs");
			Block slab = shape(state.getBlock(), "slab");
			if (back != null && stairs instanceof StairBlock) {
				plan.set(x, y, z, stairs.defaultBlockState().setValue(StairBlock.FACING, back));
			} else if (slab instanceof SlabBlock && plan.random.nextBoolean()) {
				plan.set(x, y, z, slab);
			}
		});
	}

	private static boolean empty(Plan plan, int x, int z) {
		for (int y = 1; y < plan.height; y++) {
			if (plan.solid(x, y, z)) {
				return false;
			}
		}
		return true;
	}

	/** Gives the outline of a plot back to the ground around it. */
	private static void fray(Plan plan, int door) {
		for (int x = 0; x < plan.width; x++) {
			for (int z = 0; z < plan.depth; z++) {
				int edge = Math.min(Math.min(x, plan.width - 1 - x), Math.min(z, plan.depth - 1 - z));
				boolean path = Math.abs(x - door) < 2 && z < plan.depth / 2;
				if (!path && empty(plan, x, z) && edge < 7 * plan.noise(x / 3.0, 0, z / 3.0, 3) - 1) {
					for (int y = 0; y < plan.height; y++) {
						plan.set(x, y, z, (BlockState) null);
					}
				}
			}
		}
	}

	/** Moss, grass, bushes and rubble under the open sky, and perhaps a tree. */
	private static void overgrow(Plan plan, double wear) {
		boolean tree = false;
		for (int x = 0; x < plan.width; x++) {
			for (int z = 0; z < plan.depth; z++) {
				if (!plan.solid(x, 0, z) || !plan.get(x, 0, z).isSolidRender() || plan.fixed(x, 1, z) || !empty(plan, x, z)) {
					continue;
				}
				double green = plan.noise(x / 3.2, 0, z / 3.2, 11);
				if (green < 0.60 - 0.12 * wear) {
					if (plan.random.nextInt(14) == 0) {
						Block slab = shape(plan.get(x, 0, z).getBlock(), "slab");
						plan.set(x, 1, z, slab == Blocks.AIR ? Blocks.MOSS_CARPET : slab);
					}
					continue;
				}
				plan.set(x, 0, z, plan.random.nextInt(3) == 0 ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK);
				if (!tree && plan.trees && green > 0.62 && x > 2 && z > 2 && x < plan.width - 3 && z < plan.depth - 3 && plan.random.nextInt(10) == 0) {
					tree = tree(plan, x, z);
					continue;
				}
				switch (plan.random.nextInt(9)) {
					case 0, 1, 2, 3 -> plan.set(x, 1, z, Blocks.SHORT_GRASS);
					case 4 -> plan.set(x, 1, z, Blocks.FERN);
					case 5 -> plan.set(x, 1, z, leaves());
					default -> {
					}
				}
			}
		}
	}

	private static BlockState leaves() {
		return Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
	}

	private static boolean tree(Plan plan, int x, int z) {
		int trunk = 4 + plan.random.nextInt(3);
		if (trunk + 2 >= plan.height) {
			return false;
		}
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				for (int dy = -2; dy <= 1; dy++) {
					double distance = Math.sqrt(dx * dx + dz * dz + dy * dy * 1.6) + plan.random.nextDouble() * 0.5;
					int y = trunk + dy;
					if (distance < 2.5 && plan.inside(x + dx, y, z + dz) && !plan.solid(x + dx, y, z + dz)) {
						plan.set(x + dx, y, z + dz, leaves());
					}
				}
			}
		}
		plan.box(x, 1, z, x, trunk, z, Blocks.OAK_LOG);
		return true;
	}
}

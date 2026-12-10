package dev.hemicraft.worldgen;

import com.mojang.serialization.MapCodec;
import dev.hemicraft.logistics.oil.OilContent;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;

/**
 * An oil deposit built like a real one. Underground, a flattened, uneven dome of porous sandstone holds the oil under
 * a cap of packed mud (the shale that keeps it in), with a pocket of gas at the top and a little water at the bottom.
 * A crooked seep rises from it through gravel to a tar pit on the surface: an uneven dark pool in a crater of mud,
 * coarse dirt and gravel with dead bushes, sometimes with the bones of an animal that got stuck. The pit is what
 * gives the deposit away from the surface. Only generated on land (surface above sea level).
 */
public record OilWellFeature() implements Feature {
	public static final MapCodec<OilWellFeature> CODEC = MapCodec.unit(OilWellFeature::new);
	public static final int MIN_RADIUS = 4;
	public static final int MAX_RADIUS = 7;

	@Override
	public MapCodec<OilWellFeature> codec() {
		return CODEC;
	}

	@Override
	public boolean place(WorldGenLevel level, ChunkGenerator chunkGenerator, RandomSource random, BlockPos origin) {
		int surface = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, origin.getX(), origin.getZ()) - 1;
		if (surface <= level.getSeaLevel()) {
			return false;
		}
		int radius = MIN_RADIUS + random.nextInt(MAX_RADIUS - MIN_RADIUS + 1);
		int centerY = Math.min(20 + random.nextInt(21), surface - radius - 6);
		if (centerY - radius <= level.getMinY() + 1) {
			return false;
		}
		return generate(level, random, new BlockPos(origin.getX(), centerY, origin.getZ()), radius, surface);
	}

	/** Builds the deposit around {@code center} with its tar pit at height {@code surface}; also used by tests. */
	public static boolean generate(WorldGenLevel level, RandomSource random, BlockPos center, int radius, int surface) {
		Shape shape = new Shape(random, radius);
		reservoir(level, random, center, shape);
		BlockPos top = seep(level, random, center.above(shape.top()), surface);
		pit(level, random, top, surface);
		return true;
	}

	/** The size of the dome and the waves that make it uneven. */
	private record Shape(double rx, double ry, double rz, double[] phase, double[] frequency) {
		Shape(RandomSource random, int radius) {
			this(radius * (1.2 + random.nextDouble() * 0.4), Math.max(1.4, radius * 0.7), radius * (1.2 + random.nextDouble() * 0.4),
				new double[] {random.nextDouble() * 6.3, random.nextDouble() * 6.3, random.nextDouble() * 6.3},
				new double[] {0.45 + random.nextDouble() * 0.3, 0.45 + random.nextDouble() * 0.3, 0.3 + random.nextDouble() * 0.3});
		}

		/** Below 1 inside the dome, 1 at its edge. */
		double at(int dx, int dy, int dz) {
			double wave = Math.sin(dx * frequency[0] + phase[0]) * Math.sin(dz * frequency[1] + phase[1]) * 0.5
				+ Math.sin((dx + dz) * frequency[2] + dy * 0.7 + phase[2]) * 0.5;
			double x = dx / rx, y = dy / ry, z = dz / rz;
			return x * x + y * y + z * z + wave * 0.22;
		}

		int top() {
			return (int) Math.ceil(ry);
		}
	}

	private static void reservoir(WorldGenLevel level, RandomSource random, BlockPos center, Shape shape) {
		BlockState oil = OilContent.OIL.block().defaultBlockState();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int reachX = (int) Math.ceil(shape.rx() * 1.3) + 1, reachY = (int) Math.ceil(shape.ry() * 1.3) + 1, reachZ = (int) Math.ceil(shape.rz() * 1.3) + 1;
		double gas = shape.ry() * 0.55, water = -shape.ry() * 0.6;
		for (int dx = -reachX; dx <= reachX; dx++) {
			for (int dy = -reachY; dy <= reachY; dy++) {
				for (int dz = -reachZ; dz <= reachZ; dz++) {
					double f = shape.at(dx, dy, dz);
					if (f > 1.45) {
						continue;
					}
					pos.setWithOffset(center, dx, dy, dz);
					if (f <= 1) {
						// gas rises to the top, water sinks to the bottom, the oil lies between
						set(level, pos, dy >= gas ? Blocks.AIR.defaultBlockState() : dy <= water ? Blocks.WATER.defaultBlockState() : oil);
					} else if (dy > 0) {
						set(level, pos, Blocks.PACKED_MUD.defaultBlockState()); // the cap rock
					} else {
						// the porous rock the oil soaked into, with the coal of old swamps here and there
						int roll = random.nextInt(20);
						set(level, pos, (roll == 0 ? Blocks.COAL_ORE : roll < 5 ? Blocks.SMOOTH_SANDSTONE : Blocks.SANDSTONE).defaultBlockState());
					}
				}
			}
		}
	}

	/** A crooked column of oil from the top of the dome up to just below the surface; returns where it ends. */
	private static BlockPos seep(WorldGenLevel level, RandomSource random, BlockPos from, int surface) {
		BlockState oil = OilContent.OIL.block().defaultBlockState();
		BlockPos.MutableBlockPos pos = from.mutable();
		BlockPos.MutableBlockPos side = new BlockPos.MutableBlockPos();
		int x = from.getX(), z = from.getZ();
		for (int y = from.getY(); y < surface; y++) {
			set(level, pos.set(x, y, z), oil);
			if (random.nextInt(3) == 0) {
				// a step sideways on the same level keeps the column joined face to face
				Direction step = Direction.Plane.HORIZONTAL.getRandomDirection(random);
				if (Math.abs(x + step.getStepX() - from.getX()) <= 3 && Math.abs(z + step.getStepZ() - from.getZ()) <= 3) {
					x += step.getStepX();
					z += step.getStepZ();
					set(level, pos.set(x, y, z), oil);
				}
			}
		}
		// gravel around the seep, which also keeps the oil in where it passes a cave
		for (int y = from.getY(); y < surface; y++) {
			for (int dx = -4; dx <= 4; dx++) {
				for (int dz = -4; dz <= 4; dz++) {
					pos.set(from.getX() + dx, y, from.getZ() + dz);
					if (!level.getBlockState(pos).is(OilContent.OIL.block())) {
						continue;
					}
					for (Direction direction : Direction.Plane.HORIZONTAL) {
						side.setWithOffset(pos, direction);
						BlockState there = level.getBlockState(side);
						if (!there.is(OilContent.OIL.block()) && (!there.isSolid() || random.nextInt(3) == 0) && side.getY() < surface - 1) {
							set(level, side, Blocks.GRAVEL.defaultBlockState());
						}
					}
				}
			}
		}
		return new BlockPos(x, surface, z);
	}

	/** The tar pit around {@code top}: an uneven pool sunk a little into the ground. */
	private static void pit(WorldGenLevel level, RandomSource random, BlockPos top, int surface) {
		BlockState oil = OilContent.OIL.block().defaultBlockState();
		double radius = 1.8 + random.nextDouble() * 2.2;
		double p1 = random.nextDouble() * 6.3, p2 = random.nextDouble() * 6.3;
		int reach = (int) Math.ceil(radius) + 3;
		// the ground of each column near the pit; the pool lies at the lowest of them so it never spills
		Map<Long, Integer> ground = new HashMap<>();
		Map<Long, Double> distance = new HashMap<>();
		int pool = surface;
		for (int dx = -reach; dx <= reach; dx++) {
			for (int dz = -reach; dz <= reach; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz) + Math.sin(Math.atan2(dz, dx) * 3 + p1) * 0.6 + Math.sin(Math.atan2(dz, dx) * 5 + p2) * 0.35;
				Integer height = groundAt(level, top.getX() + dx, top.getZ() + dz, surface);
				if (height == null) {
					continue;
				}
				long key = BlockPos.asLong(top.getX() + dx, 0, top.getZ() + dz);
				ground.put(key, height);
				distance.put(key, d);
				if (d <= radius && height < pool && height >= surface - 2) {
					pool = height;
				}
			}
		}
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (Map.Entry<Long, Double> cell : distance.entrySet()) {
			int x = BlockPos.getX(cell.getKey()), z = BlockPos.getZ(cell.getKey());
			int height = ground.get(cell.getKey());
			double d = cell.getValue();
			if (d <= radius && height >= pool && height <= pool + 3) {
				for (int y = pool + 1; y <= height + 2; y++) {
					clear(level, pos.set(x, y, z)); // the crater, and the plants over it
				}
				set(level, pos.set(x, pool, z), oil);
				if (d < radius - 1.4) {
					set(level, pos.set(x, pool - 1, z), oil); // deeper in the middle
				}
			} else if (d <= radius + 2.6 && Math.abs(height - pool) <= 3) {
				// the stained, trampled ground around the pit
				pos.set(x, height, z);
				BlockState at = level.getBlockState(pos);
				if (at.is(BlockTags.DIRT) || at.is(Blocks.GRASS_BLOCK) || at.is(Blocks.PODZOL) || at.is(Blocks.MYCELIUM) || at.is(BlockTags.SAND)
						|| at.is(Blocks.GRAVEL) || at.is(Blocks.SNOW_BLOCK)) {
					int roll = random.nextInt(10);
					set(level, pos, (roll < 4 ? Blocks.COARSE_DIRT : roll < 7 ? Blocks.MUD : roll < 9 ? Blocks.GRAVEL : Blocks.PACKED_MUD).defaultBlockState());
					clear(level, pos.move(0, 1, 0));
					if (random.nextInt(6) == 0 && level.getBlockState(pos.below()).isSolid()) {
						set(level, pos, Blocks.DEAD_BUSH.defaultBlockState());
					}
				}
			}
		}
		// keep the pool in: every side and bottom that is not oil gets mud
		for (Map.Entry<Long, Double> cell : distance.entrySet()) {
			int x = BlockPos.getX(cell.getKey()), z = BlockPos.getZ(cell.getKey());
			for (int y = pool - 1; y <= pool; y++) {
				if (!level.getBlockState(pos.set(x, y, z)).is(OilContent.OIL.block())) {
					continue;
				}
				for (Direction direction : new Direction[] {Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
					BlockPos next = pos.relative(direction);
					BlockState there = level.getBlockState(next);
					if (!there.is(OilContent.OIL.block()) && !there.isSolid()) {
						set(level, next, Blocks.MUD.defaultBlockState());
					}
				}
			}
		}
		// now and then the bones of something that walked in and never came out
		if (random.nextInt(3) == 0) {
			for (int i = 1 + random.nextInt(3); i > 0; i--) {
				pos.set(top.getX() + random.nextInt(3) - 1, pool, top.getZ() + random.nextInt(3) - 1);
				if (level.getBlockState(pos).is(OilContent.OIL.block())) {
					BlockState bone = Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS,
						Direction.Axis.VALUES[random.nextInt(Direction.Axis.VALUES.length)]);
					set(level, pos, bone);
					if (random.nextBoolean() && level.getBlockState(pos.above()).isAir()) {
						set(level, pos.above(), bone);
					}
				}
			}
		}
	}

	/** The top solid block of a column within a few blocks of {@code surface}, or null over water and holes. */
	private static Integer groundAt(WorldGenLevel level, int x, int z, int surface) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, surface + 5, z);
		for (; pos.getY() >= surface - 5; pos.move(0, -1, 0)) {
			BlockState state = level.getBlockState(pos);
			if (!state.getFluidState().isEmpty() && !state.is(OilContent.OIL.block())) {
				return null;
			}
			if (state.isSolid() && !state.is(BlockTags.LOGS) && !state.is(BlockTags.LEAVES)) {
				return pos.getY();
			}
		}
		return null;
	}

	/** Takes away plants and snow, but never a tree trunk or a solid block. */
	private static void clear(WorldGenLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!state.isAir() && (state.canBeReplaced() || state.is(BlockTags.FLOWERS) || state.is(BlockTags.SAPLINGS) || state.isSolid()
				&& !state.is(BlockTags.LOGS) && !state.is(BlockTags.LEAVES))) {
			set(level, pos, Blocks.AIR.defaultBlockState());
		}
	}

	private static void set(WorldGenLevel level, BlockPos pos, BlockState state) {
		if (!level.getBlockState(pos).is(BlockTags.FEATURES_CANNOT_REPLACE)) {
			level.setBlock(pos, state, 2);
		}
	}
}

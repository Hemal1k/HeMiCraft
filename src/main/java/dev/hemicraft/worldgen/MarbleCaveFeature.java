package dev.hemicraft.worldgen;

import com.mojang.serialization.MapCodec;
import dev.hemicraft.materials.Materials;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;

/**
 * A marble cave (ADR-0034): an underground room with a flat floor inside a two-block marble shell, inspired by
 * Project Red's marble caves. Only stone is replaced, so other caves and ores around it stay; it is skipped where
 * water or lava is near, so it never floods or drains an aquifer, and where it would come close to the surface.
 */
public record MarbleCaveFeature() implements Feature {
	public static final MapCodec<MarbleCaveFeature> CODEC = MapCodec.unit(MarbleCaveFeature::new);
	public static final int SHELL = 2;

	@Override
	public MapCodec<MarbleCaveFeature> codec() {
		return CODEC;
	}

	@Override
	public boolean place(WorldGenLevel level, ChunkGenerator chunkGenerator, RandomSource random, BlockPos origin) {
		int rx = 5 + random.nextInt(4);
		int ry = 3 + random.nextInt(2);
		int rz = 5 + random.nextInt(4);
		int surface = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, origin.getX(), origin.getZ());
		if (origin.getY() + ry + SHELL + 6 > surface) {
			return false;
		}
		return generate(level, origin, rx, ry, rz);
	}

	/** Builds the cave around {@code center} unless liquid is near; also used by tests. */
	public static boolean generate(WorldGenLevel level, BlockPos center, int rx, int ry, int rz) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int ox = rx + SHELL;
		int oy = ry + SHELL;
		int oz = rz + SHELL;
		for (int dx = -ox - 1; dx <= ox + 1; dx++) {
			for (int dy = -oy - 1; dy <= oy + 1; dy++) {
				for (int dz = -oz - 1; dz <= oz + 1; dz++) {
					if (!level.getFluidState(pos.setWithOffset(center, dx, dy, dz)).isEmpty()) {
						return false;
					}
				}
			}
		}
		for (int dx = -ox; dx <= ox; dx++) {
			for (int dy = -oy; dy <= oy; dy++) {
				for (int dz = -oz; dz <= oz; dz++) {
					if (sq(dx, ox) + sq(dy, oy) + sq(dz, oz) > 1) {
						continue;
					}
					pos.setWithOffset(center, dx, dy, dz);
					BlockState state = level.getBlockState(pos);
					boolean room = sq(dx, rx) + sq(dy, ry) + sq(dz, rz) < 1 && dy > -ry + 1;
					if (room) {
						if (state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(Materials.MARBLE)) {
							level.setBlock(pos, Blocks.CAVE_AIR.defaultBlockState(), 2);
						}
					} else if (state.is(BlockTags.BASE_STONE_OVERWORLD)) {
						level.setBlock(pos, Materials.MARBLE.defaultBlockState(), 2);
					}
				}
			}
		}
		return true;
	}

	private static double sq(int d, int r) {
		double t = (double) d / r;
		return t * t;
	}
}

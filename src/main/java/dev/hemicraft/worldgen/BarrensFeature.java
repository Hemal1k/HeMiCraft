package dev.hemicraft.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import dev.hemicraft.logistics.oil.OilContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;

/** What makes the oil barrens (ADR-0043): cracked ground, puddles of oil and dead trees. */
public record BarrensFeature(Part part) implements Feature {
	public static final MapCodec<BarrensFeature> CODEC = Part.CODEC.fieldOf("part").xmap(BarrensFeature::new, BarrensFeature::part);

	public enum Part implements StringRepresentable {
		GROUND, SEEP, DEAD_TREE;

		static final Codec<Part> CODEC = StringRepresentable.fromEnum(Part::values);

		@Override
		public String getSerializedName() {
			return name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	@Override
	public MapCodec<BarrensFeature> codec() {
		return CODEC;
	}

	@Override
	public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
		return switch (part) {
			case GROUND -> ground(level, random, origin);
			case SEEP -> seep(level, random, surface(level, origin.getX(), origin.getZ()));
			case DEAD_TREE -> tree(level, random, surface(level, origin.getX(), origin.getZ()).above());
		};
	}

	/** The topmost block of a column. */
	private static BlockPos surface(WorldGenLevel level, int x, int z) {
		return new BlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1, z);
	}

	/** Covers the chunk of {@code origin}, but only columns that lie in the biome. */
	private static boolean ground(WorldGenLevel level, RandomSource random, BlockPos origin) {
		int x0 = origin.getX() & ~15;
		int z0 = origin.getZ() & ~15;
		for (int x = x0; x < x0 + 16; x++) {
			for (int z = z0; z < z0 + 16; z++) {
				BlockPos pos = surface(level, x, z);
				if (!level.getBlockState(pos).is(Blocks.GRASS_BLOCK) || !level.getBiome(pos).is(HCFeatures.OIL_BARRENS)) {
					continue;
				}
				double patch = Biome.BIOME_INFO_NOISE.get(x / 24.0, z / 24.0) + random.nextDouble() * 0.5 - 0.25;
				Block block = patch > 0.45 ? Blocks.GRAVEL : patch > 0.05 ? Blocks.COARSE_DIRT : patch > -0.2 ? Blocks.PACKED_MUD : null;
				if (block != null) {
					level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
				}
			}
		}
		return true;
	}

	/** A puddle one block deep, only where the ground holds it in. */
	private static boolean seep(WorldGenLevel level, RandomSource random, BlockPos middle) {
		int radius = 1 + random.nextInt(3);
		boolean placed = false;
		for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-radius, 0, -radius), middle.offset(radius, 0, radius))) {
			double distance = Math.hypot(pos.getX() - middle.getX(), pos.getZ() - middle.getZ());
			if (distance < radius + random.nextDouble() * 0.6 && holds(level, pos)) {
				level.setBlock(pos, OilContent.OIL.block().defaultBlockState(), Block.UPDATE_CLIENTS);
				BlockPos above = pos.above();
				if (!level.getBlockState(above).isAir()) {
					level.setBlock(above, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
				}
				placed = true;
			}
		}
		return placed;
	}

	private static boolean holds(WorldGenLevel level, BlockPos pos) {
		BlockState oil = OilContent.OIL.block().defaultBlockState();
		if (!level.getBlockState(pos).isSolidRender() || !level.getBlockState(pos.below()).isSolidRender()
				|| level.getBlockState(pos).is(BlockTags.FEATURES_CANNOT_REPLACE) || level.getBlockState(pos.above()).isSolidRender()) {
			return false;
		}
		for (Direction side : Direction.Plane.HORIZONTAL) {
			BlockState next = level.getBlockState(pos.relative(side));
			if (next != oil && !next.isSolidRender()) {
				return false;
			}
		}
		return true;
	}

	private static boolean tree(WorldGenLevel level, RandomSource random, BlockPos foot) {
		if (!level.getBlockState(foot.below()).is(BlockTags.DIRT) && !level.getBlockState(foot.below()).is(Blocks.PACKED_MUD)
				|| !level.getFluidState(foot).isEmpty()) {
			return false;
		}
		int height = 3 + random.nextInt(4);
		for (int y = 0; y < height; y++) {
			log(level, foot.above(y), Direction.Axis.Y);
		}
		for (Direction side : Direction.Plane.HORIZONTAL) {
			if (random.nextInt(2) == 0) {
				BlockPos branch = foot.above(height / 2 + random.nextInt(height - height / 2)).relative(side);
				log(level, branch, side.getAxis());
				if (random.nextBoolean()) {
					log(level, branch.relative(side).above(), random.nextBoolean() ? Direction.Axis.Y : side.getAxis());
					log(level, branch.relative(side), side.getAxis());
				}
			}
		}
		return true;
	}

	private static void log(WorldGenLevel level, BlockPos pos, Direction.Axis axis) {
		if (level.getBlockState(pos).canBeReplaced()) {
			level.setBlock(pos, Blocks.PALE_OAK_WOOD.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis), Block.UPDATE_CLIENTS);
		}
	}
}

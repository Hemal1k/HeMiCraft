package dev.hemicraft.worldgen;

import dev.hemicraft.materials.BasaltOres;
import net.minecraft.world.level.block.Block;
import dev.hemicraft.materials.GemSet;
import dev.hemicraft.materials.Materials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.PotentSulfurState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/** Builds the part of a {@link VolcanoShape} that lies in one chunk. */
public final class VolcanoPiece extends StructurePiece {
	/** Share of the rock inside the mountain that is some ore. */
	/** Water above a geyser in a caldera lake, and how many columns of the lake have one. */
	private static final int GEYSER_DEPTH = 3;
	private static final double GEYSER_SHARE = 0.004;
	private static final double ORE_SHARE = 0.006;
	/** The magma chamber lies this far below the ground, with the conduit leading up to the crater. */
	private static final int CHAMBER_DEPTH = 20;
	private static final int CHAMBER_RADIUS = 12;
	private static final int CHAMBER_HEIGHT = 6;
	private static final double CONDUIT_RADIUS = 3.2;

	private final int x;
	private final int z;
	private final VolcanoShape shape;

	public VolcanoPiece(int x, int z, VolcanoShape shape) {
		super(HCFeatures.VOLCANO_PIECE, 0, box(x, z, shape));
		this.x = x;
		this.z = z;
		this.shape = shape;
	}

	public VolcanoPiece(CompoundTag tag) {
		super(HCFeatures.VOLCANO_PIECE, tag);
		this.x = tag.getIntOr("X", 0);
		this.z = tag.getIntOr("Z", 0);
		this.shape = new VolcanoShape(tag.read("Kind", VolcanoKind.CODEC).orElse(VolcanoKind.STRATOVOLCANO), tag.getLongOr("Seed", 0),
			tag.getIntOr("Radius", 80), tag.getIntOr("Height", 80), tag.getIntOr("BaseY", 64));
	}

	private static BoundingBox box(int x, int z, VolcanoShape shape) {
		int reach = shape.reach();
		return new BoundingBox(x - reach, shape.baseY - CHAMBER_DEPTH - CHAMBER_HEIGHT - 2, z - reach, x + reach,
			shape.baseY + shape.height + 12, z + reach);
	}

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
		tag.putInt("X", x);
		tag.putInt("Z", z);
		tag.store("Kind", VolcanoKind.CODEC, shape.kind);
		tag.putLong("Seed", shape.seed);
		tag.putInt("Radius", shape.radius);
		tag.putInt("Height", shape.height);
		tag.putInt("BaseY", shape.baseY);
	}

	@Override
	public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator, RandomSource random,
			BoundingBox chunkBB, ChunkPos chunkPos, BlockPos referencePos) {
		int reach = shape.reach();
		for (int px = Math.max(chunkBB.minX(), x - reach); px <= Math.min(chunkBB.maxX(), x + reach); px++) {
			for (int pz = Math.max(chunkBB.minZ(), z - reach); pz <= Math.min(chunkBB.maxZ(), z + reach); pz++) {
				column(level, px, pz);
			}
		}
	}

	private void column(WorldGenLevel level, int px, int pz) {
		int dx = px - x;
		int dz = pz - z;
		if (shape.slope(dx, dz) >= 1) {
			return;
		}
		int ground = ground(level, px, pz);
		int top = shape.top(dx, dz, ground);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		boolean crater = shape.inCrater(dx, dz);
		if (top <= ground && !crater) {
			// the ragged foot: some of the ground is scorched too
			if (shape.kind.active() && shape.random(dx, 11, dz) < 0.35 && level.getFluidState(pos.set(px, ground, pz)).isEmpty()) {
				set(level, pos, rock(dx, ground, dz));
			}
			return;
		}
		clearPlants(level, pos, px, pz, ground, top);
		boolean stream = !crater && shape.stream(dx, dz) && contained(level, dx, dz, top);
		boolean hot = shape.kind.active() && shape.kind != VolcanoKind.CALDERA && nearLava(dx, dz);
		boolean steep = shape.kind == VolcanoKind.ANCIENT && Math.min(Math.min(shape.top(dx + 1, dz, ground), shape.top(dx - 1, dz, ground)),
			Math.min(shape.top(dx, dz + 1, ground), shape.top(dx, dz - 1, ground))) < top - 1;
		for (int y = Math.min(ground, top) - 2; y <= top; y++) {
			BlockState state;
			if (stream && y == top) {
				state = Blocks.LAVA.defaultBlockState();
			} else if (y >= top - 2) {
				state = surface(dx, y, dz, top, crater, hot, steep);
			} else {
				// ores only in the plain basalt, so that they sit in the rock around them
				state = rock(dx, y, dz);
				if (state.is(Materials.BASALT) && shape.random(dx, y, dz) < ORE_SHARE * 1.4) {
					state = ore(shape.random(dx + 1, y, dz));
				}
			}
			set(level, pos.set(px, y, pz), state);
		}
		if (crater) {
			fillCrater(level, pos, px, pz, dx, dz, top, ground);
		}
		pockets(level, pos, dx, dz, top);
		if (shape.kind.active()) {
			depths(level, pos, dx, dz, top);
		}
	}

	private void fillCrater(WorldGenLevel level, BlockPos.MutableBlockPos pos, int px, int pz, int dx, int dz, int top, int ground) {
		int filled = top;
		if (shape.kind == VolcanoKind.CALDERA) {
			// the young cone in the middle has its own little crater of lava, the lake around it is water
			boolean vent = dx * dx + dz * dz < 0.01 * shape.craterRadius * shape.craterRadius;
			filled = vent ? Math.max(top, shape.lakeY + 4) : Math.max(top, shape.lakeY);
			BlockState fluid = (vent ? Blocks.LAVA : Blocks.WATER).defaultBlockState();
			for (int y = top + 1; y <= filled; y++) {
				set(level, pos.set(px, y, pz), fluid);
			}
			int geyser = shape.lakeY - GEYSER_DEPTH;
			if (!vent && top < geyser && shape.random(dx, 13, dz) < GEYSER_SHARE) {
				// a chimney of sulfur up from the lake bed, hot enough to erupt now and then
				for (int y = top + 1; y < geyser - 1; y++) {
					set(level, pos.set(px, y, pz), Blocks.SULFUR.defaultBlockState());
				}
				set(level, pos.set(px, geyser - 1, pz), Blocks.MAGMA_BLOCK.defaultBlockState());
				set(level, pos.set(px, geyser, pz), Blocks.POTENT_SULFUR.defaultBlockState()
					.setValue(BlockStateProperties.POTENT_SULFUR_STATE, PotentSulfurState.DORMANT));
			}
		} else if (shape.kind.active()) {
			filled = Math.max(top, shape.lakeY);
			for (int y = top + 1; y <= filled; y++) {
				set(level, pos.set(px, y, pz), Blocks.LAVA.defaultBlockState());
			}
		}
		for (int y = filled + 1; y <= ground; y++) {
			set(level, pos.set(px, y, pz), Blocks.AIR.defaultBlockState());
		}
		if (shape.kind == VolcanoKind.ANCIENT && shape.random(dx, 3, dz) < 0.07) {
			set(level, pos.set(px, top + 1, pz), Blocks.AMETHYST_CLUSTER.defaultBlockState());
		}
	}

	/** The uppermost three blocks. */
	private BlockState surface(int dx, int y, int dz, int top, boolean crater, boolean hot, boolean steep) {
		double pick = shape.random(dx, y, dz);
		if (shape.kind == VolcanoKind.ANCIENT) {
			if (crater) {
				return pick < 0.06 ? BasaltOres.of(gem((int) (shape.random(dx, 5, dz) * 3))).defaultBlockState()
					: pick < 0.45 ? Blocks.AMETHYST_BLOCK.defaultBlockState()
					: (pick < 0.75 ? Blocks.CALCITE : Blocks.SMOOTH_BASALT).defaultBlockState();
			}
			// overgrown, with bare rock on the ridges
			if (!steep && shape.noise(dx, dz, 7, 23) < 0.62) {
				return (y == top ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState();
			}
			return rock(dx, y, dz);
		}
		if (hot) {
			return pick < 0.4 ? Blocks.MAGMA_BLOCK.defaultBlockState() : pick < 0.5 ? Blocks.OBSIDIAN.defaultBlockState() : rock(dx, y, dz);
		}
		// sulfur crusts around the vents near the top
		double height = (double) (top - shape.baseY) / shape.height;
		if (height > 0.45 && shape.noise(dx, dz, 6, 29) * height > 0.62) {
			return Blocks.SULFUR.defaultBlockState();
		}
		return rock(dx, y, dz);
	}

	/** Hollows in the mountain: a crust of basalt, then calcite full of one gem, with blocks of it in the middle. */
	private void pockets(WorldGenLevel level, BlockPos.MutableBlockPos pos, int dx, int dz, int top) {
		for (VolcanoShape.Pocket pocket : shape.pockets()) {
			int px = dx - pocket.x();
			int pz = dz - pocket.z();
			int r = pocket.radius();
			if (px * px + pz * pz > r * r) {
				continue;
			}
			GemSet gem = gem(pocket.gem());
			for (int dy = -r; dy <= r; dy++) {
				int y = shape.baseY + pocket.y() + dy;
				double distance = Math.sqrt(px * px + dy * dy + pz * pz);
				if (distance > r || y > top - 3) {
					continue;
				}
				double pick = shape.random(dx, y, dz + 7);
				Block block;
				if (distance > r - 1) {
					// the gem's ore in the basalt crust, the calcite lining clean
					block = pick < 0.3 ? BasaltOres.of(gem) : Materials.BASALT;
				} else if (distance > r - 2.6) {
					block = pick < 0.04 ? gem.storageBlock : Blocks.CALCITE;
				} else {
					block = Blocks.AIR;
				}
				set(level, pos.set(x + dx, y, z + dz), block.defaultBlockState());
			}
		}
	}

	/** The magma chamber under the mountain and the conduit up to the lava lake, in a shell of basalt. */
	private void depths(WorldGenLevel level, BlockPos.MutableBlockPos pos, int dx, int dz, int top) {
		double flat = dx * dx + dz * dz;
		int centre = shape.baseY - CHAMBER_DEPTH;
		if (flat > (CHAMBER_RADIUS + 1) * (CHAMBER_RADIUS + 1)) {
			return;
		}
		for (int dy = -CHAMBER_HEIGHT - 1; dy <= CHAMBER_HEIGHT + 1; dy++) {
			double inner = flat / (CHAMBER_RADIUS * CHAMBER_RADIUS) + (double) (dy * dy) / (CHAMBER_HEIGHT * CHAMBER_HEIGHT);
			double outer = flat / ((CHAMBER_RADIUS + 1) * (CHAMBER_RADIUS + 1))
				+ (double) (dy * dy) / ((CHAMBER_HEIGHT + 1) * (CHAMBER_HEIGHT + 1));
			if (outer <= 1) {
				set(level, pos.set(x + dx, centre + dy, z + dz), inner <= 1 ? Blocks.LAVA.defaultBlockState() : rock(dx, dy, dz));
			}
		}
		boolean conduit = flat <= CONDUIT_RADIUS * CONDUIT_RADIUS;
		if (conduit || flat <= (CONDUIT_RADIUS + 1.5) * (CONDUIT_RADIUS + 1.5)) {
			for (int y = centre + (conduit ? 0 : CHAMBER_HEIGHT + 1); y <= top; y++) {
				set(level, pos.set(x + dx, y, z + dz), conduit ? Blocks.LAVA.defaultBlockState() : rock(dx, y, dz));
			}
		}
	}

	/** Lava only stays in a stream bed whose sides are at least as high as the lava, except where the stream goes on. */
	private boolean contained(WorldGenLevel level, int dx, int dz, int top) {
		for (Direction side : Direction.Plane.HORIZONTAL) {
			int nx = dx + side.getStepX();
			int nz = dz + side.getStepZ();
			if (shape.stream(nx, nz) || shape.inCrater(nx, nz)) {
				continue;
			}
			if (shape.top(nx, nz, ground(level, x + nx, z + nz)) < top) {
				return false;
			}
		}
		return true;
	}

	private boolean nearLava(int dx, int dz) {
		if (dx * dx + dz * dz < (shape.craterRadius + 1.5) * (shape.craterRadius + 1.5)) {
			return true;
		}
		for (Direction side : Direction.Plane.HORIZONTAL) {
			if (shape.stream(dx + side.getStepX(), dz + side.getStepZ())) {
				return true;
			}
		}
		return false;
	}

	/** Basalt with its cobble, in layers with the tuff and blackstone of older eruptions. */
	private BlockState rock(int dx, int y, int dz) {
		double pick = shape.random(dx, y, dz + 1000);
		int layer = Math.floorMod(y + (int) (shape.noise(dx, dz, 20, 19) * 9), 27);
		if (layer < 3 && pick < 0.8) {
			return Blocks.TUFF.defaultBlockState();
		}
		if ((layer == 13 || layer == 14) && pick < 0.7) {
			return Blocks.BLACKSTONE.defaultBlockState();
		}
		return (pick < 0.2 ? Materials.BASALT_COBBLE : pick < 0.28 ? Blocks.SMOOTH_BASALT : Materials.BASALT).defaultBlockState();
	}

	private static BlockState ore(double pick) {
		if (pick < 0.55) {
			return BasaltOres.of(gem((int) (pick / 0.55 * 3))).defaultBlockState();
		}
		return (pick < 0.75 ? Blocks.CINNABAR : pick < 0.9 ? BasaltOres.ELECTROTINE.block() : pick < 0.97 ? BasaltOres.GOLD.block()
			: BasaltOres.DIAMOND.block()).defaultBlockState();
	}

	private static GemSet gem(int index) {
		return index == 0 ? Materials.RUBY : index == 1 ? Materials.SAPPHIRE : Materials.PERIDOT;
	}

	private static int ground(WorldGenLevel level, int px, int pz) {
		return level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, px, pz) - 1;
	}

	/** Removes plants, snow and leaves that would be left hanging over the new surface. */
	private static void clearPlants(WorldGenLevel level, BlockPos.MutableBlockPos pos, int px, int pz, int ground, int top) {
		for (int y = Math.min(ground, top) + 1; y <= top + 12; y++) {
			BlockState above = level.getBlockState(pos.set(px, y, pz));
			if (!above.isAir() && above.getFluidState().isEmpty()
				&& (above.canBeReplaced() || above.is(BlockTags.LEAVES) || above.is(BlockTags.LOGS))) {
				level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
			}
		}
	}

	private static void set(WorldGenLevel level, BlockPos pos, BlockState state) {
		if (!level.getBlockState(pos).is(BlockTags.FEATURES_CANNOT_REPLACE)) {
			level.setBlock(pos, state, 2);
		}
	}
}

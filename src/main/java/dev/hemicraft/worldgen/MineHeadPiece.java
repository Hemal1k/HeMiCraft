package dev.hemicraft.worldgen;

import dev.hemicraft.core.config.CommonConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;

/** A headframe on the surface with a ladder shaft down to the first room of a mineshaft. */
public final class MineHeadPiece extends StructurePiece {
	private static final int REACH = 4;
	private static final int FRAME = 9;

	private final int x;
	private final int z;
	private final int floor;
	private final int surface;

	private MineHeadPiece(int x, int z, int floor, int surface) {
		super(HCFeatures.MINE_HEAD_PIECE, 0, new BoundingBox(x - REACH, floor, z - REACH, x + REACH, surface + FRAME + 5, z + REACH));
		this.x = x;
		this.z = z;
		this.floor = floor;
		this.surface = surface;
	}

	public MineHeadPiece(CompoundTag tag) {
		super(HCFeatures.MINE_HEAD_PIECE, tag);
		x = tag.getIntOr("X", 0);
		z = tag.getIntOr("Z", 0);
		floor = tag.getIntOr("Floor", 0);
		surface = tag.getIntOr("Surface", 64);
	}

	/** Over half of the mines, where the ground is dry. The choice does not touch the random numbers of the mine itself. */
	public static void add(StructurePiecesBuilder builder, Structure.GenerationContext context) {
		int x = context.chunkPos().getBlockX(2) + 4;
		int z = context.chunkPos().getBlockZ(2) + 4;
		if (!CommonConfig.get().worldgen.mineHeads || (context.chunkPos().hashCode() * 31L + context.seed() >> 3 & 1) == 0) {
			return;
		}
		StructurePiece room = builder.findCollisionPiece(new BoundingBox(x, context.heightAccessor().getMinY(), z, x, context.heightAccessor().getMaxY(), z));
		int surface = context.chunkGenerator().getFirstFreeHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
		if (room != null && surface > context.chunkGenerator().getSeaLevel() && surface > room.getBoundingBox().maxY() + 6) {
			builder.addPiece(new MineHeadPiece(x, z, room.getBoundingBox().minY(), surface));
		}
	}

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
		tag.putInt("X", x);
		tag.putInt("Z", z);
		tag.putInt("Floor", floor);
		tag.putInt("Surface", surface);
	}

	@Override
	public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunk,
			ChunkPos chunkPos, BlockPos reference) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int dx = -REACH; dx <= REACH; dx++) {
			for (int dz = -REACH; dz <= REACH; dz++) {
				pos.set(x + dx, surface, z + dz);
				if (!chunk.isInside(pos)) {
					continue;
				}
				shaft(level, pos, dx, dz);
				head(level, pos, dx, dz, random);
			}
		}
	}

	private void shaft(WorldGenLevel level, BlockPos.MutableBlockPos pos, int dx, int dz) {
		int distance = Math.max(Math.abs(dx), Math.abs(dz));
		if (distance > 2) {
			return;
		}
		boolean ladder = dx == 0 && dz == -1;
		boolean back = dx == 0 && dz == -2;
		for (int y = floor + 1; y < surface; y++) {
			pos.setY(y);
			BlockState old = level.getBlockState(pos);
			if (ladder) {
				set(level, pos, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
			} else if (back) {
				set(level, pos, Blocks.SPRUCE_PLANKS.defaultBlockState());
			} else if (distance < 2) {
				if (!old.isAir()) {
					set(level, pos, Blocks.AIR.defaultBlockState());
				}
			} else if (y > floor + 7 && (!old.getFluidState().isEmpty() || old.isAir() || old.getBlock() instanceof FallingBlock)) {
				// keeps caves, water and sand out of the shaft
				set(level, pos, (y % 4 == 0 ? Blocks.SPRUCE_LOG : Blocks.SPRUCE_PLANKS).defaultBlockState());
			}
		}
	}

	private void head(WorldGenLevel level, BlockPos.MutableBlockPos pos, int dx, int dz, RandomSource random) {
		int ax = Math.abs(dx);
		int az = Math.abs(dz);
		boolean shaft = Math.max(ax, az) < 2;
		if (!shaft) {
			boolean corner = ax + az > 2 * REACH - 2;
			if (!corner) {
				set(level, pos.setY(surface - 1), (random.nextInt(3) == 0 ? Blocks.GRAVEL : random.nextBoolean() ? Blocks.COBBLESTONE : Blocks.STONE_BRICKS)
					.defaultBlockState());
				for (int y = surface - 2; y > surface - 9 && !level.getBlockState(pos.setY(y)).isSolidRender(); y--) {
					set(level, pos, Blocks.COBBLESTONE.defaultBlockState());
				}
			}
		}
		for (int y = surface; y <= surface + FRAME + 5; y++) {
			Block block = frame(dx, dz, ax, az, y - surface, random);
			pos.setY(y);
			if (block != null) {
				set(level, pos, block.defaultBlockState());
			} else if (y < surface + 4 && !level.getBlockState(pos).isAir()) {
				set(level, pos, Blocks.AIR.defaultBlockState());
			}
		}
	}

	/** Legs leaning towards a wheel, with the rope hanging into the shaft. */
	private static Block frame(int dx, int dz, int ax, int az, int y, RandomSource random) {
		int lean = 3 - y / 4;
		if (y <= FRAME && ax == lean && az == lean || y > 0 && y <= FRAME && y % 4 == 3 && Math.max(ax, az) == lean && Math.min(ax, az) <= lean) {
			return Blocks.STRIPPED_SPRUCE_LOG;
		}
		double wheel = Math.hypot(dz, y - FRAME - 2);
		if (dx == 0 && wheel > 1.6 && wheel < 2.7) {
			return RuinContent.RUSTY_PLATING;
		}
		if (dx == 0 && wheel < 0.5 || y == FRAME + 1 && ax == 1 && az == 1 || ax == 1 && dz == 0 && y == FRAME + 2) {
			return Blocks.STRIPPED_SPRUCE_LOG;
		}
		if (y == 0 && dx == -3 && az == 0) {
			return RuinContent.DERELICT_MACHINE;
		}
		return dx == 0 && dz == 0 && y < FRAME && y >= 0 ? Blocks.IRON_CHAIN : null;
	}

	private static void set(WorldGenLevel level, BlockPos pos, BlockState state) {
		level.setBlock(pos, state, Block.UPDATE_CLIENTS);
	}
}

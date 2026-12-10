package dev.hemicraft.automation;

import net.minecraft.world.level.material.PushReaction;
import dev.hemicraft.core.Protection;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.piston.MovingPistonBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Finds and moves a frame structure by one block (ADR-0019). Blocks without a block entity travel as vanilla moving
 * piston blocks, so clients see them slide and entities standing on them are carried; blocks with a block entity
 * (chests, machines, other motors) jump at once with all their data.
 */
public final class FrameMover {
	/** Most blocks one motor moves at once. */
	public static final int MAX_BLOCKS = 256;
	private static final int REMOVE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_MOVE_BY_PISTON
		| Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS | Block.UPDATE_SUPPRESS_DROPS;
	private static final int PLACE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_MOVE_BY_PISTON;

	private FrameMover() {
	}

	/**
	 * The structure in front of the motor at {@code motor}: the block in front, and when it is a frame every frame
	 * reachable through frames plus the blocks touching them. The motor itself never joins through its front face, only
	 * through another face (which makes a self-moving machine). Returns null when the structure is too big.
	 */
	public static @Nullable List<BlockPos> structure(ServerLevel level, BlockPos motor, Direction facing) {
		BlockPos start = motor.relative(facing);
		if (!movable(level, start, level.getBlockState(start))) {
			return List.of();
		}
		Set<BlockPos> found = new LinkedHashSet<>();
		Deque<BlockPos> queue = new ArrayDeque<>();
		found.add(start);
		queue.add(start);
		while (!queue.isEmpty()) {
			BlockPos pos = queue.poll();
			if (!(level.getBlockState(pos).getBlock() instanceof MotionFrameBlock)) {
				continue;
			}
			for (Direction side : Direction.values()) {
				BlockPos next = pos.relative(side);
				if (found.contains(next) || pos.equals(start) && next.equals(motor)) {
					continue;
				}
				if (!movable(level, next, level.getBlockState(next))) {
					continue;
				}
				found.add(next);
				if (found.size() > MAX_BLOCKS) {
					return null;
				}
				queue.add(next);
			}
		}
		return new ArrayList<>(found);
	}

	/**
	 * Air, plain fluids, unbreakable blocks, blocks already moving and blocks a piston would break (doors, beds, torches) stay
	 * behind, and so does everything beyond the loaded world.
	 */
	private static boolean movable(ServerLevel level, BlockPos pos, BlockState state) {
		return level.isLoaded(pos) && !state.isAir() && state.getPistonPushReaction() != PushReaction.POPPED && !(state.getBlock() instanceof LiquidBlock) && !state.is(Blocks.MOVING_PISTON)
			&& state.getDestroySpeed(level, pos) >= 0;
	}

	/** Whether every block of {@code blocks} has room one step towards {@code direction} and {@code motor} may move it. */
	public static boolean canMove(ServerLevel level, @Nullable BlockEntity motor, List<BlockPos> blocks, Direction direction) {
		Set<BlockPos> set = Set.copyOf(blocks);
		for (BlockPos pos : blocks) {
			BlockPos target = pos.relative(direction);
			if (!Protection.mayChange(level, motor, pos)) {
				return false;
			}
			if (set.contains(target)) {
				continue;
			}
			if (!level.isInWorldBounds(target) || !level.isLoaded(target) || !level.getWorldBorder().isWithinBounds(target)
					|| !level.getBlockState(target).canBeReplaced() || !Protection.mayChange(level, motor, target)) {
				return false;
			}
		}
		return true;
	}

	/** Moves {@code blocks} one step towards {@code direction}; {@link #canMove} must have said yes. */
	public static void move(ServerLevel level, List<BlockPos> blocks, Direction direction) {
		List<BlockState> states = new ArrayList<>(blocks.size());
		List<@Nullable CompoundTag> data = new ArrayList<>(blocks.size());
		for (BlockPos pos : blocks) {
			states.add(level.getBlockState(pos));
			BlockEntity entity = level.getBlockEntity(pos);
			data.add(entity == null ? null : entity.saveWithFullMetadata(level.registryAccess()));
		}
		for (BlockPos pos : blocks) {
			level.removeBlockEntity(pos);
			level.setBlock(pos, Blocks.AIR.defaultBlockState(), REMOVE_FLAGS);
		}
		for (int i = 0; i < blocks.size(); i++) {
			BlockPos target = blocks.get(i).relative(direction);
			BlockState state = states.get(i);
			CompoundTag tag = data.get(i);
			if (tag == null) {
				BlockState moving = Blocks.MOVING_PISTON.defaultBlockState().setValue(MovingPistonBlock.FACING, direction);
				level.setBlock(target, moving, PLACE_FLAGS);
				level.setBlockEntity(MovingPistonBlock.newMovingBlockEntity(target, moving, state, direction, true, false));
			} else {
				level.setBlock(target, state, PLACE_FLAGS);
				BlockEntity entity = BlockEntity.loadStatic(target, state, tag, level.registryAccess());
				if (entity != null) {
					level.setBlockEntity(entity);
				}
			}
		}
		Set<BlockPos> touched = new LinkedHashSet<>(blocks);
		for (BlockPos pos : blocks) {
			touched.add(pos.relative(direction));
		}
		for (BlockPos pos : touched) {
			level.updateNeighborsAt(pos, level.getBlockState(pos).getBlock());
		}
		// a chest that left its other half becomes a single chest, and so does the half left behind
		Set<BlockPos> around = new LinkedHashSet<>(touched);
		for (BlockPos pos : touched) {
			for (Direction side : Direction.values()) {
				around.add(pos.relative(side));
			}
		}
		for (BlockPos target : around) {
			if (!level.isLoaded(target)) {
				continue;
			}
			BlockState state = level.getBlockState(target);
			BlockState updated = state.is(Blocks.MOVING_PISTON) ? state : Block.updateFromNeighbourShapes(state, level, target);
			if (updated != state && !updated.isAir()) {
				level.setBlock(target, updated, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			}
		}
	}
}

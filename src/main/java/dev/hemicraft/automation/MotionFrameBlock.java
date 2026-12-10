package dev.hemicraft.automation;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A wooden lattice that sticks to all six neighbours: a frame motor moves every frame connected to the block in front
 * of it together with the blocks touching those frames (ADR-0019).
 */
public class MotionFrameBlock extends Block {
	public MotionFrameBlock(Properties properties) {
		super(properties);
	}

	/** A block state predicate that is always false (view blocking, suffocation, redstone conduction). */
	public static boolean never(BlockState state, BlockGetter level, BlockPos pos) {
		return false;
	}
}

package dev.hemicraft.redstone.lamp;

import dev.hemicraft.api.redstone.RedstoneInput;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.redstone.Orientation;
import org.jspecify.annotations.Nullable;

/**
 * Seven-segment display (ADR-0034): shows the strongest redstone signal around it as a hexadecimal digit 0–F on its
 * front. A bundled cable next to it sets the digit in binary from its first four channels (white = 1, orange = 2,
 * magenta = 4, light blue = 8); the larger of the two values wins.
 */
public class SegmentDisplayBlock extends Block {
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	public static final IntegerProperty VALUE = BlockStateProperties.POWER;

	public SegmentDisplayBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(VALUE, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, VALUE);
	}

	/** The digit this display shows for the inputs around {@code pos}. */
	public static int value(Level level, BlockPos pos) {
		return Math.max(level.getBestNeighborSignal(pos), RedstoneInput.bundledChannels(level, pos) & 0xF);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite())
			.setValue(VALUE, value(context.getLevel(), context.getClickedPos()));
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation,
			boolean movedByPiston) {
		if (level.isClientSide()) {
			return;
		}
		int value = value(level, pos);
		if (state.getValue(VALUE) != value) {
			level.setBlock(pos, state.setValue(VALUE, value), Block.UPDATE_CLIENTS);
		}
	}
}

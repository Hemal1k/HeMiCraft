package dev.hemicraft.redstone.lamp;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.redstone.Orientation;
import org.jspecify.annotations.Nullable;

/**
 * Coloured lamp: lights at once with any redstone signal and is dark without one. Inverted lamps are no longer made
 * (ADR-0067); those in old worlds behave like plain lamps and switch over at their next update or random tick.
 * Light level 15 when lit.
 */
public class LampBlock extends Block {
	public static final BooleanProperty LIT = BlockStateProperties.LIT;

	private final DyeColor color;
	private final boolean inverted;

	public LampBlock(DyeColor color, boolean inverted, Properties properties) {
		super(properties);
		this.color = color;
		this.inverted = inverted;
		registerDefaultState(stateDefinition.any().setValue(LIT, false));
	}

	public DyeColor color() {
		return color;
	}

	/** A lamp of the old inverted kind: no longer made, works like a plain lamp. */
	public boolean inverted() {
		return inverted;
	}

	public static final String LEGACY = "tooltip.hemicraft.legacy_inverted_lamp";

	@Override
	protected boolean isRandomlyTicking(BlockState state) {
		return inverted;
	}

	@Override
	protected void randomTick(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, net.minecraft.util.RandomSource random) {
		neighborChanged(state, level, pos, this, null, false);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(LIT);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(LIT, context.getLevel().hasNeighborSignal(context.getClickedPos()));
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation,
			boolean movedByPiston) {
		if (level.isClientSide()) {
			return;
		}
		boolean lit = level.hasNeighborSignal(pos);
		if (state.getValue(LIT) != lit) {
			level.setBlock(pos, state.setValue(LIT, lit), Block.UPDATE_CLIENTS);
		}
	}
}

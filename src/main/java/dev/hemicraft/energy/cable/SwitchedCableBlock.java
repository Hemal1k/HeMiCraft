package dev.hemicraft.energy.cable;

import dev.hemicraft.energy.net.EnergyNets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * The two IC2 cables that are whole blocks (ADR-0069). A detector cable gives a redstone signal while energy flows through
 * it; a splitter cable stops conducting while it has a redstone signal. Both carry 8192 EU at 0.5 EU loss per block.
 */
public class SwitchedCableBlock extends CableBlock {
	public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

	public enum Kind { DETECTOR, SPLITTER }

	private final Kind kind;

	public SwitchedCableBlock(Kind kind, Properties properties) {
		super(CableType.GLASS_FIBRE, properties);
		this.kind = kind;
		registerDefaultState(defaultBlockState().setValue(POWERED, false));
	}

	public Kind kind() {
		return kind;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(POWERED);
	}

	@Override
	public long lossMilli() {
		return 500;
	}

	@Override
	public long capacity() {
		return 8192;
	}

	@Override
	public boolean conducts(BlockState state) {
		return kind != Kind.SPLITTER || !state.getValue(POWERED);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Shapes.block();
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Shapes.block();
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
			BlockHitResult hit) {
		return InteractionResult.TRY_WITH_EMPTY_HAND;
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation, boolean movedByPiston) {
		if (kind == Kind.SPLITTER && !level.isClientSide()) {
			boolean powered = level.hasNeighborSignal(pos);
			if (powered != state.getValue(POWERED)) {
				level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_ALL);
				EnergyNets.markDirty(level);
			}
		}
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		super.onPlace(state, level, pos, oldState, movedByPiston);
		if (kind == Kind.SPLITTER && !oldState.is(this)) {
			neighborChanged(level.getBlockState(pos), level, pos, this, null, false);
		}
	}

	@Override
	protected boolean isSignalSource(BlockState state) {
		return kind == Kind.DETECTOR;
	}

	@Override
	protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
		return kind == Kind.DETECTOR && state.getValue(POWERED) ? 15 : 0;
	}
}

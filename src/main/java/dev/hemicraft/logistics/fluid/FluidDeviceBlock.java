package dev.hemicraft.logistics.fluid;

import dev.hemicraft.energy.net.EnergyNets;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorageUtil;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** Block of a {@link FluidDeviceBlockEntity}: buckets fill and empty it, comparators read it. */
public class FluidDeviceBlock extends BaseEntityBlock {
	private final Supplier<? extends BlockEntityType<? extends FluidDeviceBlockEntity>> type;
	private final BiFunction<BlockPos, BlockState, ? extends FluidDeviceBlockEntity> factory;
	private final VoxelShape shape;

	public FluidDeviceBlock(Supplier<? extends BlockEntityType<? extends FluidDeviceBlockEntity>> type,
			BiFunction<BlockPos, BlockState, ? extends FluidDeviceBlockEntity> factory, VoxelShape shape, Properties properties) {
		super(properties);
		this.type = type;
		this.factory = factory;
		this.shape = shape;
	}

	public FluidDeviceBlock(Supplier<? extends BlockEntityType<? extends FluidDeviceBlockEntity>> type,
			BiFunction<BlockPos, BlockState, ? extends FluidDeviceBlockEntity> factory, Properties properties) {
		this(type, factory, Shapes.block(), properties);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return shape;
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return factory.apply(pos, state);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
		if (level.isClientSide() || blockEntityType != type.get()) {
			return null;
		}
		return (tickLevel, pos, tickState, blockEntity) -> ((FluidDeviceBlockEntity) blockEntity).serverTick((ServerLevel) tickLevel);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
			BlockHitResult hit) {
		if (level.getBlockEntity(pos) instanceof FluidDeviceBlockEntity device) {
			Storage<FluidVariant> storage = device.bucketStorage();
			if (storage != null && FluidStorageUtil.interactWithFluidStorage(storage, player, hand)) {
				return InteractionResult.SUCCESS;
			}
		}
		return InteractionResult.TRY_WITH_EMPTY_HAND;
	}

	@Override
	protected boolean hasAnalogOutputSignal(BlockState state) {
		return true;
	}

	@Override
	protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
		return level.getBlockEntity(pos) instanceof FluidDeviceBlockEntity device ? device.comparatorLevel() : 0;
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		super.onPlace(state, level, pos, oldState, movedByPiston);
		if (!oldState.is(this)) {
			EnergyNets.markDirty(level);
		}
	}

	@Override
	protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
		super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
		EnergyNets.markDirty(level);
	}
}

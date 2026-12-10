package dev.hemicraft.logistics.pipe;

import java.util.function.Supplier;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Fluid pipe; the fluid lives in {@link FluidPipeBlockEntity}. */
public class FluidPipeBlock extends AbstractPipeBlock {
	private final Supplier<BlockEntityType<FluidPipeBlockEntity>> entityType;

	public FluidPipeBlock(PipeType type, Supplier<BlockEntityType<FluidPipeBlockEntity>> entityType, Properties properties) {
		super(type, properties);
		this.entityType = entityType;
	}

	@Override
	protected boolean sameKind(Block other) {
		return other instanceof FluidPipeBlock;
	}

	@Override
	protected boolean hasStorage(Level level, BlockPos neighbor, Direction face) {
		return FluidStorage.SIDED.find(level, neighbor, face) != null;
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new FluidPipeBlockEntity(entityType.get(), pos, state);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
		if (level.isClientSide() || blockEntityType != entityType.get()) {
			return null;
		}
		return (tickLevel, pos, tickState, be) -> ((FluidPipeBlockEntity) be).serverTick((ServerLevel) tickLevel);
	}
}

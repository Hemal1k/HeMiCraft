package dev.hemicraft.logistics.pipe;

import dev.hemicraft.automation.BlockBreakerBlock;
import net.minecraft.world.level.LevelReader;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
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

/** Item transport pipe; the items themselves live in {@link PipeBlockEntity}. */
public class ItemPipeBlock extends AbstractPipeBlock {
	private final Supplier<BlockEntityType<PipeBlockEntity>> entityType;

	public ItemPipeBlock(PipeType type, Supplier<BlockEntityType<PipeBlockEntity>> entityType, Properties properties) {
		super(type, properties);
		this.entityType = entityType;
	}

	@Override
	protected boolean sameKind(Block other) {
		return other instanceof ItemPipeBlock;
	}

	/** Block breakers have no storage to ask for, but put what they break into the pipe behind them. */
	@Override
	public boolean connects(LevelReader level, BlockPos pos, Direction direction) {
		BlockState neighbor = level.getBlockState(pos.relative(direction));
		return neighbor.getBlock() instanceof BlockBreakerBlock
			? type().connectsToBlocks() && neighbor.getValue(BlockBreakerBlock.FACING) == direction
			: super.connects(level, pos, direction);
	}

	@Override
	protected boolean hasStorage(Level level, BlockPos neighbor, Direction face) {
		return ItemStorage.SIDED.find(level, neighbor, face) != null;
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new PipeBlockEntity(entityType.get(), pos, state);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
		if (blockEntityType != entityType.get()) {
			return null;
		}
		return level.isClientSide()
			? (tickLevel, pos, tickState, be) -> ((PipeBlockEntity) be).clientTick()
			: (tickLevel, pos, tickState, be) -> ((PipeBlockEntity) be).serverTick((ServerLevel) tickLevel);
	}
}

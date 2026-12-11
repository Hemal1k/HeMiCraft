package dev.hemicraft.logistics.oil;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;

/**
 * A placeable mod fluid (oil, fuel). Since 26.4 one fluid holds both the source and the flowing form (its SOURCE
 * state); its {@link Kind} holds the registered fluid, block and bucket, and how the fluid spreads.
 */
public final class HCFluid extends FlowingFluid {
	/** Everything registered for one fluid; filled in during registration. */
	public static final class Kind {
		final int tickDelay;
		final int slopeFindDistance;
		final int dropOff;
		HCFluid fluid;
		LiquidBlock block;
		Item bucket;

		/**
		 * @param tickDelay         ticks between spreading steps (water 5, lava 30)
		 * @param slopeFindDistance how far the fluid looks for a way down (water 4, lava 2)
		 * @param dropOff           level lost per block (water 1, lava 2)
		 */
		public Kind(int tickDelay, int slopeFindDistance, int dropOff) {
			this.tickDelay = tickDelay;
			this.slopeFindDistance = slopeFindDistance;
			this.dropOff = dropOff;
		}

		/** The fluid (its default state is the source). */
		public HCFluid source() {
			return fluid;
		}

		public LiquidBlock block() {
			return block;
		}

		public Item bucket() {
			return bucket;
		}
	}

	private final Kind kind;

	public HCFluid(Kind kind, Fluid.Properties properties) {
		super(properties);
		this.kind = kind;
	}

	@Override
	protected boolean canConvertToSource(ServerLevel level) {
		return false;
	}

	@Override
	protected void beforeDestroyingBlock(LevelAccessor level, BlockPos pos, BlockState state) {
		BlockEntity blockEntity = state.hasBlockEntity() ? level.getBlockEntity(pos) : null;
		Block.dropResources(state, level, pos, blockEntity);
	}

	@Override
	protected int getSlopeFindDistance(LevelReader level) {
		return kind.slopeFindDistance;
	}

	@Override
	protected int getDropOff(LevelReader level) {
		return kind.dropOff;
	}

	@Override
	public int getTickDelay(LevelReader level) {
		return kind.tickDelay;
	}

	@Override
	protected boolean canBeReplacedWith(FluidState state, BlockGetter level, BlockPos pos, FluidState other, Direction direction) {
		return direction == Direction.DOWN && !other.is(this);
	}

	@Override
	protected BlockState createLegacyBlock(FluidState state) {
		return kind.block.defaultBlockState().setValue(LiquidBlock.LEVEL, getLegacyLevel(state));
	}
}

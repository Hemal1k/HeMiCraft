package dev.hemicraft.logistics.oil;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;

/**
 * A placeable mod fluid (oil, fuel). Both forms of one fluid share a {@link Kind} that holds the registered
 * source, flowing fluid, block and bucket, and how the fluid spreads.
 */
public abstract class HCFluid extends FlowingFluid {
	/** Everything the two forms of one fluid share; filled in during registration. */
	public static final class Kind {
		final int tickDelay;
		final int slopeFindDistance;
		final int dropOff;
		Source source;
		Flowing flowing;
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

		public Source source() {
			return source;
		}

		public Flowing flowing() {
			return flowing;
		}

		public LiquidBlock block() {
			return block;
		}

		public Item bucket() {
			return bucket;
		}
	}

	protected final Kind kind;

	protected HCFluid(Kind kind) {
		this.kind = kind;
	}

	@Override
	public Fluid getFlowing() {
		return kind.flowing;
	}

	@Override
	public Fluid getSource() {
		return kind.source;
	}

	@Override
	public Item getBucket() {
		return kind.bucket;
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
	public boolean isSame(Fluid other) {
		return other == kind.source || other == kind.flowing;
	}

	@Override
	protected boolean canBeReplacedWith(FluidState state, BlockGetter level, BlockPos pos, Fluid other, Direction direction) {
		return direction == Direction.DOWN && !isSame(other);
	}

	@Override
	protected float getExplosionResistance() {
		return 100.0F;
	}

	@Override
	protected BlockState createLegacyBlock(FluidState state) {
		return kind.block.defaultBlockState().setValue(LiquidBlock.LEVEL, getLegacyLevel(state));
	}

	@Override
	public Optional<SoundEvent> getPickupSound() {
		return Optional.of(SoundEvents.BUCKET_FILL);
	}

	public static final class Source extends HCFluid {
		public Source(Kind kind) {
			super(kind);
		}

		@Override
		public int getAmount(FluidState state) {
			return 8;
		}

		@Override
		public boolean isSource(FluidState state) {
			return true;
		}
	}

	public static final class Flowing extends HCFluid {
		public Flowing(Kind kind) {
			super(kind);
		}

		@Override
		protected void createFluidStateDefinition(StateDefinition.Builder<Fluid, FluidState> builder) {
			super.createFluidStateDefinition(builder);
			builder.add(LEVEL);
		}

		@Override
		public int getAmount(FluidState state) {
			return state.getValue(LEVEL);
		}

		@Override
		public boolean isSource(FluidState state) {
			return false;
		}
	}
}

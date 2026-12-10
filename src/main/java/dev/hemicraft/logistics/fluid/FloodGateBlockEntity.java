package dev.hemicraft.logistics.fluid;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.base.FilteringStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import org.jspecify.annotations.Nullable;

/**
 * Takes fluid in and places it as source blocks around and below itself, one bucket every {@link #INTERVAL} ticks,
 * always filling the lowest free spot first (nearest among equals), so pools fill from the bottom up.
 */
public class FloodGateBlockEntity extends FluidDeviceBlockEntity {
	public static final long BUCKETS = 2;
	public static final int INTERVAL = 16;
	public static final int RADIUS = 32;
	public static final int MAX_BLOCKS = 4096;

	private final Storage<FluidVariant> outside = FilteringStorage.insertOnlyOf(tank);
	private int cooldown;

	public FloodGateBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state, BUCKETS);
	}

	@Override
	protected boolean acceptsFluid(FluidVariant variant) {
		return variant.getFluid() instanceof FlowingFluid;
	}

	@Override
	public Storage<FluidVariant> storage(@Nullable Direction side) {
		return outside;
	}

	@Override
	protected void tick(ServerLevel level) {
		if (--cooldown > 0 || tank.amount < FluidConstants.BUCKET || !(tank.variant.getFluid() instanceof FlowingFluid fluid)) {
			return;
		}
		cooldown = INTERVAL;
		BlockPos target = lowestFreeSpot(level, fluid);
		if (target != null && level.setBlock(target, fluid.getSource(false).createLegacyBlock(), Block.UPDATE_ALL)) {
			tank.amount -= FluidConstants.BUCKET;
			if (tank.amount == 0) {
				tank.variant = FluidVariant.blank();
			}
			setChanged();
		}
	}

	private @Nullable BlockPos lowestFreeSpot(ServerLevel level, Fluid fluid) {
		Set<BlockPos> seen = new HashSet<>();
		ArrayDeque<BlockPos> queue = new ArrayDeque<>();
		seen.add(worldPosition);
		for (Direction direction : Direction.values()) {
			if (direction != Direction.UP) {
				BlockPos next = worldPosition.relative(direction);
				seen.add(next);
				queue.add(next);
			}
		}
		BlockPos best = null;
		while (!queue.isEmpty() && seen.size() < MAX_BLOCKS) {
			BlockPos pos = queue.poll();
			if (!passable(level, pos, fluid)) {
				continue;
			}
			if (!level.getFluidState(pos).isSource() && (best == null || pos.getY() < best.getY())) {
				best = pos;
			}
			for (Direction direction : Direction.values()) {
				BlockPos next = pos.relative(direction);
				if (next.getY() <= worldPosition.getY() && next.distManhattan(worldPosition) <= RADIUS && level.isLoaded(next) && seen.add(next)) {
					queue.add(next);
				}
			}
		}
		return best;
	}

	/** Air, or the same fluid (flowing or source) that the gate can spread through. */
	private static boolean passable(ServerLevel level, BlockPos pos, Fluid fluid) {
		BlockState state = level.getBlockState(pos);
		return state.isAir() || state.getFluidState().getType().isSame(fluid) && state.getBlock() instanceof LiquidBlock;
	}
}

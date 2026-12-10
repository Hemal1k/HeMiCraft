package dev.hemicraft.logistics.fluid;

import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.machine.EnergyBuffer;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;
import net.fabricmc.fabric.api.transfer.v1.storage.base.FilteringStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Pumps fluid source blocks from below, one bucket per second for {@link #EU_PER_BUCKET} EU, farthest and highest
 * sources first so a lake drains from its edges. Every fluid is removed, water too (vanilla infinite-water pools refill
 * themselves on their own). The pumped fluid
 * goes into a 16-bucket tank that pushes into the storages beside and above the pump.
 */
public class PumpBlockEntity extends FluidDeviceBlockEntity {
	public static final long BUCKETS = 16;
	public static final long EU_PER_BUCKET = 10;
	public static final int INTERVAL = 20;
	/** How far down the pump looks for fluid. */
	public static final int MAX_DEPTH = 64;
	/** Horizontal reach of one fluid body and its size limit. */
	public static final int MAX_DISTANCE = 64;
	public static final int MAX_BLOCKS = 4096;

	private final EnergyBuffer energy;
	private final Storage<FluidVariant> outside = FilteringStorage.extractOnlyOf(tank);
	private int cooldown;

	public PumpBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state, BUCKETS);
		this.energy = new EnergyBuffer(1_000, EnergyTier.LV, EnergyTier.LV.packet(), EnergyTier.LV, 0, this,
			() -> level == null ? 0 : level.getGameTime(), this::setChanged);
	}

	public EnergyBuffer energy() {
		return energy;
	}

	@Override
	public Storage<FluidVariant> storage(@Nullable Direction side) {
		return outside;
	}

	@Override
	protected void tick(ServerLevel level) {
		if (--cooldown <= 0) {
			cooldown = INTERVAL;
			if (energy.stored() >= EU_PER_BUCKET && tank.getCapacity() - tank.amount >= FluidConstants.BUCKET && pumpOnce(level)) {
				energy.consume(EU_PER_BUCKET);
			}
		}
		if (tank.amount > 0) {
			for (Direction direction : Direction.values()) {
				if (direction == Direction.DOWN) {
					continue;
				}
				Storage<FluidVariant> target = FluidStorage.SIDED.find(level, worldPosition.relative(direction), direction.getOpposite());
				if (target != null) {
					StorageUtil.move(tank, target, variant -> true, FluidConstants.BUCKET, null);
				}
			}
		}
	}

	/** Takes one source block from the fluid body below; false when there is nothing to pump. */
	private boolean pumpOnce(ServerLevel level) {
		BlockPos start = null;
		for (int depth = 1; depth <= MAX_DEPTH; depth++) {
			BlockPos pos = worldPosition.below(depth);
			if (level.isOutsideBuildHeight(pos)) {
				return false;
			}
			if (!level.getFluidState(pos).isEmpty()) {
				start = pos;
				break;
			}
			if (!level.getBlockState(pos).isAir()) {
				return false;
			}
		}
		if (start == null) {
			return false;
		}
		Fluid fluid = level.getFluidState(start).getType();
		BlockPos source = farthestSource(level, start, fluid);
		if (source == null) {
			return false;
		}
		FluidState sourceState = level.getFluidState(source);
		FluidVariant variant = FluidVariant.of(sourceState.getType());
		try (Transaction transaction = Transaction.openOuter()) {
			if (tank.insert(variant, FluidConstants.BUCKET, transaction) != FluidConstants.BUCKET) {
				return false;
			}
			BlockState state = level.getBlockState(source);
			if (!(state.getBlock() instanceof BucketPickup pickup) || pickup.pickupBlock(null, level, source, state).isEmpty()) {
				return false;
			}
			transaction.commit();
		}
		return true;
	}

	/** Breadth-first through the connected fluid; the highest source, farthest from the start among those, wins. */
	private static @Nullable BlockPos farthestSource(ServerLevel level, BlockPos start, Fluid fluid) {
		Set<BlockPos> seen = new HashSet<>();
		ArrayDeque<BlockPos> queue = new ArrayDeque<>();
		queue.add(start);
		seen.add(start);
		BlockPos best = null;
		while (!queue.isEmpty() && seen.size() < MAX_BLOCKS) {
			BlockPos pos = queue.poll();
			FluidState state = level.getFluidState(pos);
			if (state.isSource() && (best == null || pos.getY() >= best.getY())) {
				best = pos;
			}
			for (Direction direction : Direction.values()) {
				BlockPos next = pos.relative(direction);
				if (Math.abs(next.getX() - start.getX()) > MAX_DISTANCE || Math.abs(next.getZ() - start.getZ()) > MAX_DISTANCE
						|| !level.isLoaded(next) || !seen.add(next)) {
					continue;
				}
				if (level.getFluidState(next).getType().isSame(fluid)) {
					queue.add(next);
				}
			}
		}
		return best;
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		energy.load(input);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		energy.save(output);
	}
}

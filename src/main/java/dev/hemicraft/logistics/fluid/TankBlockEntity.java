package dev.hemicraft.logistics.fluid;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;
import net.fabricmc.fabric.api.transfer.v1.storage.base.CombinedStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Sixteen buckets of one fluid. Stacked tanks act as one column: fluid sinks into the tank below, and pipes and buckets reach
 * the whole column from any of its tanks.
 */
public class TankBlockEntity extends FluidDeviceBlockEntity {
	public static final long BUCKETS = 16;
	/** How fast fluid sinks into the tank below, per tick. */
	public static final long FALL_RATE = FluidConstants.BUCKET;

	public TankBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state, BUCKETS);
	}

	@Override
	public Storage<FluidVariant> storage(@Nullable Direction side) {
		if (level == null || !(level.getBlockEntity(worldPosition.above()) instanceof TankBlockEntity)
				&& !(level.getBlockEntity(worldPosition.below()) instanceof TankBlockEntity)) {
			return tank;
		}
		TankBlockEntity bottom = this;
		FluidVariant fluid = tank.variant;
		while (level.getBlockEntity(bottom.worldPosition.below()) instanceof TankBlockEntity next && (fluid.isBlank() || next.holds(fluid))) {
			bottom = next;
			fluid = fluid.isBlank() ? next.tank.variant : fluid;
		}
		List<Storage<FluidVariant>> column = new ArrayList<>();
		for (TankBlockEntity next = bottom; next != null && (fluid.isBlank() || next.holds(fluid));) {
			column.add(next.tank);
			fluid = fluid.isBlank() ? next.tank.variant : fluid;
			next = level.getBlockEntity(next.worldPosition.above()) instanceof TankBlockEntity above ? above : null;
		}
		return new CombinedStorage<>(column);
	}

	/** Whether this tank is empty or has the same fluid in it. */
	private boolean holds(FluidVariant fluid) {
		return tank.variant.isBlank() || tank.variant.equals(fluid);
	}

	@Override
	protected void tick(ServerLevel level) {
		if (tank.amount > 0 && level.getBlockEntity(worldPosition.below()) instanceof TankBlockEntity below) {
			StorageUtil.move(tank, below.tank, variant -> true, FALL_RATE, null);
		}
	}
}

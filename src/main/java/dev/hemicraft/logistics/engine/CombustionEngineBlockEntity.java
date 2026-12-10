package dev.hemicraft.logistics.engine;

import dev.hemicraft.logistics.LogisticsContent;
import dev.hemicraft.machine.MachineLayout;
import dev.hemicraft.machine.MachineMenu;
import java.util.List;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.base.SingleFluidStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.base.CombinedStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.base.FilteringStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Burns liquid fuel ({@link CombustionFuels}: oil, fuel). It keeps heating while it works, so it needs water as
 * coolant: one millibucket takes away one degree above the ideal heat. Without water it overheats.
 */
public class CombustionEngineBlockEntity extends EngineBlockEntity {
	public static final int INPUT_SLOT = 0;
	public static final int OUTPUT_SLOT = 1;
	public static final long TANK_BUCKETS = 4;
	/** Fuel is drawn in tenths of a bucket. */
	public static final long FUEL_PORTION = FluidConstants.BUCKET / 10;
	public static final long DROPLETS_PER_DEGREE = FluidConstants.BUCKET / 1000;
	/** Most heat the coolant removes per tick. */
	public static final double MAX_COOLING = 1.0;

	public final SingleFluidStorage fuel = tank(true);
	public final SingleFluidStorage coolant = tank(false);
	private final Storage<FluidVariant> outside = FilteringStorage.insertOnlyOf(new CombinedStorage<>(List.of(fuel, coolant)));
	private int portionLeft;
	private long portionPower;

	public CombustionEngineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
	}

	private SingleFluidStorage tank(boolean forFuel) {
		return new SingleFluidStorage() {
			@Override
			protected long getCapacity(FluidVariant variant) {
				return TANK_BUCKETS * FluidConstants.BUCKET;
			}

			@Override
			protected boolean canInsert(FluidVariant variant) {
				return forFuel ? CombustionFuels.get(variant.getFluid()) != null : variant.isOf(Fluids.WATER);
			}

			@Override
			protected void onFinalCommit() {
				setChanged();
			}
		};
	}

	public Storage<FluidVariant> storage() {
		return outside;
	}

	@Override
	public MachineLayout layout() {
		return LogisticsContent.COMBUSTION_ENGINE_LAYOUT;
	}

	@Override
	protected MenuType<MachineMenu> menuType() {
		return LogisticsContent.COMBUSTION_ENGINE_MENU;
	}

	@Override
	protected boolean acceptsInput(int slot, ItemStack stack) {
		if (!(stack.getItem() instanceof BucketItem bucket)) {
			return false;
		}
		Fluid fluid = bucket.getContent();
		return fluid.isSame(Fluids.WATER) || CombustionFuels.get(fluid) != null;
	}

	@Override
	protected boolean needsCoolant() {
		return true;
	}

	@Override
	protected boolean canRun(ServerLevel level) {
		return portionLeft > 0 || !fuel.isResourceBlank() && fuel.amount >= FUEL_PORTION;
	}

	@Override
	protected long burn(ServerLevel level) {
		if (portionLeft <= 0) {
			CombustionFuels.Fuel type = CombustionFuels.get(fuel.variant.getFluid());
			if (type == null || fuel.amount < FUEL_PORTION) {
				return 0;
			}
			fuel.amount -= FUEL_PORTION;
			if (fuel.amount == 0) {
				fuel.variant = FluidVariant.blank();
			}
			portionLeft = Math.max(1, type.ticksPerBucket() / 10);
			portionPower = type.milliEuPerTick();
		}
		portionLeft--;
		progress = (int) (1000L * fuel.amount / fuel.getCapacity());
		return portionPower;
	}

	@Override
	protected double heatGain() {
		return 0.5;
	}

	@Override
	protected double cool(ServerLevel level) {
		double wanted = Math.min(MAX_COOLING, heat - IDEAL_HEAT);
		long droplets = Math.min(coolant.amount, (long) Math.ceil(wanted * DROPLETS_PER_DEGREE));
		if (droplets <= 0) {
			return 0;
		}
		coolant.amount -= droplets;
		if (coolant.amount == 0) {
			coolant.variant = FluidVariant.blank();
		}
		return Math.min(wanted, (double) droplets / DROPLETS_PER_DEGREE);
	}

	@Override
	protected void tick(ServerLevel level) {
		emptyBucket();
		super.tick(level);
	}

	/** Pours a bucket from the input slot into the matching tank; the empty bucket goes to the output slot. */
	private void emptyBucket() {
		ItemStack input = items.get(INPUT_SLOT);
		if (!(input.getItem() instanceof BucketItem bucket) || bucket.getContent() == Fluids.EMPTY) {
			return;
		}
		ItemStack output = items.get(OUTPUT_SLOT);
		if (!output.isEmpty() && (!output.is(Items.BUCKET) || output.getCount() >= output.getMaxStackSize())) {
			return;
		}
		try (Transaction transaction = Transaction.openOuter()) {
			if (outside.insert(FluidVariant.of(bucket.getContent()), FluidConstants.BUCKET, transaction) != FluidConstants.BUCKET) {
				return;
			}
			transaction.commit();
		}
		input.shrink(1);
		if (output.isEmpty()) {
			items.set(OUTPUT_SLOT, new ItemStack(Items.BUCKET));
		} else {
			output.grow(1);
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		input.child("fuel").ifPresent(fuel::readValue);
		input.child("coolant").ifPresent(coolant::readValue);
		portionLeft = input.getIntOr("portion_left", 0);
		portionPower = input.getLongOr("portion_power", 0);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		fuel.writeValue(output.child("fuel"));
		coolant.writeValue(output.child("coolant"));
		output.putInt("portion_left", portionLeft);
		output.putLong("portion_power", portionPower);
	}
}

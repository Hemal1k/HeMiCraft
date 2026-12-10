package dev.hemicraft.logistics.oil;

import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.logistics.LogisticsContent;
import dev.hemicraft.machine.MachineBlockEntity;
import dev.hemicraft.machine.MachineLayout;
import dev.hemicraft.machine.MachineMenu;
import java.util.List;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.base.SingleFluidStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.base.CombinedStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.base.FilteringStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Refines oil into the same amount of fuel: 10 mB per tick for {@link #EU_PER_TICK} EU/t (one bucket = 100 ticks,
 * 800 EU). Oil comes in through pipes or buckets (slot 0, empty buckets to slot 1); fuel leaves through pipes or
 * fills empty buckets (slot 2, full buckets to slot 3).
 */
public class RefineryBlockEntity extends MachineBlockEntity {
	public static final int OIL_IN = 0;
	public static final int OIL_OUT = 1;
	public static final int FUEL_IN = 2;
	public static final int FUEL_OUT = 3;
	public static final long EU_PER_TICK = 8;
	public static final long DROPLETS_PER_TICK = FluidConstants.BUCKET / 100;
	public static final long TANK = 4 * FluidConstants.BUCKET;

	public final SingleFluidStorage oil = tank(true);
	public final SingleFluidStorage fuel = tank(false);
	private final Storage<FluidVariant> outside = new CombinedStorage<>(
		List.of(FilteringStorage.insertOnlyOf(oil), FilteringStorage.extractOnlyOf(fuel)));

	public RefineryBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state, 2_000, EnergyTier.LV, EnergyTier.LV.packet(), EnergyTier.ULV, 0);
	}

	private SingleFluidStorage tank(boolean input) {
		return new SingleFluidStorage() {
			@Override
			protected long getCapacity(FluidVariant variant) {
				return TANK;
			}

			@Override
			protected boolean canInsert(FluidVariant variant) {
				return variant.isOf(input ? OilContent.OIL.source() : OilContent.FUEL.source());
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
		return LogisticsContent.REFINERY_LAYOUT;
	}

	@Override
	protected MenuType<MachineMenu> menuType() {
		return LogisticsContent.REFINERY_MENU;
	}

	@Override
	protected boolean acceptsInput(int slot, ItemStack stack) {
		return slot == OIL_IN ? stack.is(OilContent.OIL.bucket()) : stack.is(Items.BUCKET);
	}

	@Override
	protected void tick(ServerLevel level) {
		pourOilBucket();
		fillFuelBucket();
		long perTick = upgrades().draw(EU_PER_TICK);
		long droplets = Math.min(Math.round(DROPLETS_PER_TICK * upgrades().speed()), Math.min(oil.amount, TANK - fuel.amount));
		boolean working = droplets > 0 && energy.consume(perTick);
		if (working) {
			oil.amount -= droplets;
			if (oil.amount == 0) {
				oil.variant = FluidVariant.blank();
			}
			fuel.variant = FluidVariant.of(OilContent.FUEL.source());
			fuel.amount += droplets;
			setChanged();
		}
		rate = working ? (int) (perTick * 10) : 0;
		progress = (int) (1000L * fuel.amount / TANK);
		setActive(level, working);
	}

	private void pourOilBucket() {
		ItemStack input = items.get(OIL_IN);
		if (!input.is(OilContent.OIL.bucket()) || TANK - oil.amount < FluidConstants.BUCKET || !canOutput(OIL_OUT, Items.BUCKET)) {
			return;
		}
		input.shrink(1);
		output(OIL_OUT, new ItemStack(Items.BUCKET));
		oil.variant = FluidVariant.of(OilContent.OIL.source());
		oil.amount += FluidConstants.BUCKET;
		setChanged();
	}

	private void fillFuelBucket() {
		ItemStack input = items.get(FUEL_IN);
		if (!input.is(Items.BUCKET) || fuel.amount < FluidConstants.BUCKET || !canOutput(FUEL_OUT, OilContent.FUEL.bucket())) {
			return;
		}
		input.shrink(1);
		output(FUEL_OUT, new ItemStack(OilContent.FUEL.bucket()));
		fuel.amount -= FluidConstants.BUCKET;
		if (fuel.amount == 0) {
			fuel.variant = FluidVariant.blank();
		}
		setChanged();
	}

	private boolean canOutput(int slot, net.minecraft.world.item.Item item) {
		ItemStack stack = items.get(slot);
		return stack.isEmpty() || stack.is(item) && stack.getCount() < stack.getMaxStackSize();
	}

	private void output(int slot, ItemStack stack) {
		if (items.get(slot).isEmpty()) {
			items.set(slot, stack);
		} else {
			items.get(slot).grow(1);
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		input.child("oil").ifPresent(oil::readValue);
		input.child("fuel").ifPresent(fuel::readValue);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		oil.writeValue(output.child("oil"));
		fuel.writeValue(output.child("fuel"));
	}
}

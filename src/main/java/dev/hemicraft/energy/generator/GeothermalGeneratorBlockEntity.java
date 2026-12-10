package dev.hemicraft.energy.generator;

import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.energy.EnergyContent;
import dev.hemicraft.machine.MachineLayout;
import dev.hemicraft.machine.MachineMenu;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.base.SingleFluidStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Turns lava into 20 EU/t; one bucket gives 10 000 EU. Lava comes from buckets in the input slot or from any fluid
 * transfer (pipes, other mods) into the 8-bucket tank.
 */
public class GeothermalGeneratorBlockEntity extends BaseGeneratorBlockEntity {
	public static final int INPUT_SLOT = 0;
	public static final int OUTPUT_SLOT = 1;
	public static final int CHARGE_SLOT = 2;
	public static final long EU_PER_TICK = 20;
	public static final long EU_PER_BUCKET = 10_000;
	/** Droplets of lava burnt per tick (20 EU/t at 10 000 EU per 81 000 droplets). */
	public static final long DROPLETS_PER_TICK = FluidConstants.BUCKET * EU_PER_TICK / EU_PER_BUCKET;

	public final SingleFluidStorage tank = new SingleFluidStorage() {
		@Override
		protected long getCapacity(FluidVariant variant) {
			return 8 * FluidConstants.BUCKET;
		}

		@Override
		protected boolean canInsert(FluidVariant variant) {
			return variant.isOf(Fluids.LAVA);
		}

		@Override
		protected boolean canExtract(FluidVariant variant) {
			return false;
		}

		@Override
		protected void onFinalCommit() {
			setChanged();
		}
	};

	public GeothermalGeneratorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state, 2_400, EnergyTier.LV, EnergyTier.LV.packet());
	}

	@Override
	public MachineLayout layout() {
		return EnergyContent.GEOTHERMAL_LAYOUT;
	}

	@Override
	protected MenuType<MachineMenu> menuType() {
		return EnergyContent.GEOTHERMAL_MENU;
	}

	@Override
	protected int chargeSlot() {
		return CHARGE_SLOT;
	}

	@Override
	protected boolean acceptsInput(int slot, ItemStack stack) {
		return stack.is(Items.LAVA_BUCKET);
	}

	@Override
	protected long produceMilli(ServerLevel level) {
		fillFromBucket();
		progress = (int) (1000L * tank.amount / tank.getCapacity());
		if (tank.amount < DROPLETS_PER_TICK) {
			return 0;
		}
		tank.amount -= DROPLETS_PER_TICK;
		if (tank.amount == 0) {
			tank.variant = FluidVariant.blank();
		}
		setChanged();
		return EU_PER_TICK * 1000;
	}

	private void fillFromBucket() {
		ItemStack input = items.get(INPUT_SLOT);
		if (!input.is(Items.LAVA_BUCKET) || tank.getCapacity() - tank.amount < FluidConstants.BUCKET) {
			return;
		}
		ItemStack output = items.get(OUTPUT_SLOT);
		if (!output.isEmpty() && (!output.is(Items.BUCKET) || output.getCount() >= output.getMaxStackSize())) {
			return;
		}
		input.shrink(1);
		if (output.isEmpty()) {
			items.set(OUTPUT_SLOT, new ItemStack(Items.BUCKET));
		} else {
			output.grow(1);
		}
		tank.variant = FluidVariant.of(Fluids.LAVA);
		tank.amount += FluidConstants.BUCKET;
		setChanged();
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		input.child("tank").ifPresent(tank::readValue);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		tank.writeValue(output.child("tank"));
	}
}

package dev.hemicraft.energy.generator;

import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.machine.HorizontalMachineBlock;
import dev.hemicraft.machine.ItemEnergy;
import dev.hemicraft.machine.MachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * A generator: produces energy inside the block and offers it on all six faces. Production is counted in milli-EU so
 * slow generators (water and wind mills) can make fractions of an EU per tick.
 */
public abstract class BaseGeneratorBlockEntity extends MachineBlockEntity {
	private long milliCarry;

	protected BaseGeneratorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, long capacity, EnergyTier tier, long maxOutput) {
		super(type, pos, state, capacity, EnergyTier.ULV, 0, tier, maxOutput);
	}

	/** Milli-EU produced this tick (may change internal fuel state). Only called while the buffer has room. */
	protected abstract long produceMilli(ServerLevel level);

	/** Slot charged from the buffer, or -1. */
	protected int chargeSlot() {
		return -1;
	}

	@Override
	protected boolean inputFace(Direction side) {
		return false;
	}

	@Override
	protected boolean outputFace(Direction side) {
		return true;
	}

	@Override
	protected final void tick(ServerLevel level) {
		long milli = energy.stored() < energy.capacity() ? produceMilli(level) : 0;
		milliCarry += milli;
		if (milliCarry >= 1000) {
			energy.generate(milliCarry / 1000);
			milliCarry %= 1000;
		}
		rate = (int) (milli / 100);
		setActive(level, milli > 0);
		if (chargeSlot() >= 0) {
			ItemEnergy.charge(this, chargeSlot(), energy, energy.maxOutput());
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		milliCarry = input.getLongOr("milli_carry", 0);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putLong("milli_carry", milliCarry);
	}
}

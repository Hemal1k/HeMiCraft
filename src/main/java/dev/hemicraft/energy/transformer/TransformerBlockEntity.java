package dev.hemicraft.energy.transformer;

import dev.hemicraft.api.redstone.RedstoneInput;
import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.energy.EnergyContent;
import dev.hemicraft.energy.net.EnergyNets;
import dev.hemicraft.machine.DirectionalMachineBlock;
import dev.hemicraft.machine.MachineBlockEntity;
import dev.hemicraft.machine.MachineLayout;
import dev.hemicraft.machine.MachineMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Converts between a tier and the next one. The front face is the high-voltage side. Without redstone it steps down
 * (high in at the front, low out of the other five faces); with a redstone signal it steps up.
 */
public class TransformerBlockEntity extends MachineBlockEntity {
	private final EnergyTier low;
	private final EnergyTier high;
	private boolean stepUp;

	public TransformerBlockEntity(BlockEntityType<?> type, EnergyTier low, BlockPos pos, BlockState state) {
		super(type, pos, state, 4 * low.up().packet(), low.up(), 4 * low.up().packet(), low, low.up().packet());
		this.low = low;
		this.high = low.up();
	}

	public boolean stepUp() {
		return stepUp;
	}

	@Override
	public MachineLayout layout() {
		return EnergyContent.TRANSFORMER_LAYOUT;
	}

	@Override
	protected MenuType<MachineMenu> menuType() {
		return EnergyContent.TRANSFORMER_MENU;
	}

	private Direction front() {
		return getBlockState().getValue(DirectionalMachineBlock.FACING);
	}

	@Override
	protected boolean inputFace(Direction side) {
		return (side == front()) != stepUp;
	}

	@Override
	protected boolean outputFace(Direction side) {
		return (side == front()) == stepUp;
	}

	private void applyMode() {
		long capacity = energy.capacity();
		if (stepUp) {
			energy.setRates(low, capacity, high, high.packet());
		} else {
			energy.setRates(high, capacity, low, high.packet());
		}
		rate = stepUp ? 1 : 0;
	}

	@Override
	protected void tick(ServerLevel level) {
		if (level.getGameTime() % 10 != 0) {
			return;
		}
		boolean powered = RedstoneInput.powered(level, worldPosition);
		if (powered != stepUp) {
			stepUp = powered;
			applyMode();
			setChanged();
			EnergyNets.markDirty(level);
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		stepUp = input.getBooleanOr("step_up", false);
		applyMode();
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putBoolean("step_up", stepUp);
	}
}

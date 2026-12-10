package dev.hemicraft.automation;

import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.api.redstone.RedstoneInput;
import dev.hemicraft.machine.DirectionalMachineBlock;
import dev.hemicraft.machine.MachineBlockEntity;
import dev.hemicraft.machine.MachineLayout;
import dev.hemicraft.machine.MachineMenu;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * On a rising redstone edge pushes the frame structure in front of it one block forwards, for {@link #COST_PER_BLOCK}
 * EU per moved block (ADR-0019). LV powered through any face except the front.
 */
public class FrameMotorBlockEntity extends MachineBlockEntity {
	public static final long COST_PER_BLOCK = 10;
	public static final long CAPACITY = 4_000;
	/** Ticks a motor waits after a move, so a clock cannot run faster than the slide animation. */
	public static final int COOLDOWN = 4;

	private boolean powered;
	private int cooldown;

	public FrameMotorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state, CAPACITY, EnergyTier.LV, EnergyTier.LV.packet(), EnergyTier.ULV, 0);
	}

	@Override
	public MachineLayout layout() {
		return AutomationContent.FRAME_MOTOR_LAYOUT;
	}

	@Override
	protected MenuType<MachineMenu> menuType() {
		return AutomationContent.FRAME_MOTOR_MENU;
	}

	private Direction facing() {
		return getBlockState().getValue(DirectionalMachineBlock.FACING);
	}

	@Override
	protected boolean inputFace(Direction side) {
		return side != facing();
	}

	@Override
	protected void tick(ServerLevel level) {
		if (cooldown > 0) {
			cooldown--;
		}
		boolean now = RedstoneInput.powered(level, worldPosition);
		if (now == powered) {
			return;
		}
		powered = now;
		setChanged();
		if (now && cooldown == 0) {
			push(level);
		}
	}

	/** Moves the structure if it fits and the buffer pays for it; returns whether it moved. */
	public boolean push(ServerLevel level) {
		Direction facing = facing();
		List<BlockPos> blocks = FrameMover.structure(level, worldPosition, facing);
		if (blocks == null || blocks.isEmpty() || !FrameMover.canMove(level, this, blocks, facing)) {
			return false;
		}
		long cost = COST_PER_BLOCK * blocks.size();
		if (energy.stored() < cost || !energy.consume(cost)) {
			return false;
		}
		cooldown = COOLDOWN;
		setChanged();
		FrameMover.move(level, blocks, facing);
		return true;
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		powered = input.getBooleanOr("powered", false);
		cooldown = input.getIntOr("cooldown", 0);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putBoolean("powered", powered);
		output.putInt("cooldown", cooldown);
	}
}

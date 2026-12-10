package dev.hemicraft.energy.storage;

import dev.hemicraft.energy.EnergyContent;
import dev.hemicraft.machine.DirectionalMachineBlock;
import dev.hemicraft.machine.ItemEnergy;
import dev.hemicraft.machine.MachineBlockEntity;
import dev.hemicraft.machine.MachineLayout;
import dev.hemicraft.machine.MachineMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * BatBox, CESU, MFE and MFSU. Energy leaves through the front face only (the face pointing at the player when placed)
 * and enters through the other five. Slot 0 charges an item, slot 1 drains one. Keeps its energy when broken.
 */
public class StorageBlockEntity extends MachineBlockEntity {
	public static final int CHARGE_SLOT = 0;
	public static final int DISCHARGE_SLOT = 1;

	private final StorageTier tier;

	public StorageBlockEntity(BlockEntityType<?> type, StorageTier tier, BlockPos pos, BlockState state) {
		// Input is only limited by the tier check: a storage block takes every packet its tier tolerates.
		super(type, pos, state, tier.capacity(), tier.tier(), tier.capacity(), tier.tier(), tier.tier().packet());
		this.tier = tier;
	}

	public StorageTier tier() {
		return tier;
	}

	@Override
	public MachineLayout layout() {
		return EnergyContent.STORAGE_LAYOUT;
	}

	@Override
	protected MenuType<MachineMenu> menuType() {
		return EnergyContent.STORAGE_MENU;
	}

	private Direction front() {
		return getBlockState().getValue(DirectionalMachineBlock.FACING);
	}

	@Override
	protected boolean inputFace(Direction side) {
		return side != front();
	}

	@Override
	protected boolean outputFace(Direction side) {
		return side == front();
	}

	@Override
	protected boolean keepsEnergy() {
		return true;
	}

	/** Fill gauge: channel c (white = 0) is on while the buffer is at least (c + 1) / 16 full; black means full. */
	@Override
	protected int bundledOutput() {
		long capacity = Math.max(1, energy.capacity());
		int filled = (int) Math.min(16, energy.stored() * 16 / capacity);
		return (1 << filled) - 1;
	}

	@Override
	protected void tick(ServerLevel level) {
		long packet = tier.tier().packet();
		ItemEnergy.charge(this, CHARGE_SLOT, energy, packet);
		ItemEnergy.discharge(this, DISCHARGE_SLOT, energy, packet);
	}
}

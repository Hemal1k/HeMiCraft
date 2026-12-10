package dev.hemicraft.processing;

import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.machine.MachineLayout;
import dev.hemicraft.machine.MachineMenu;
import dev.hemicraft.machine.ProcessingMachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Smelts vanilla furnace recipes with energy: 3 EU/t for 130 ticks (faster than a furnace, 390 EU per item). */
public class ElectricFurnaceBlockEntity extends ProcessingMachineBlockEntity {
	public static final int CAPACITY = 416;
	public static final int TIME = 130;
	public static final long EU_PER_TICK = 3;

	public ElectricFurnaceBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state, CAPACITY, EnergyTier.LV);
	}

	@Override
	public MachineLayout layout() {
		return ProcessingContent.LAYOUT;
	}

	@Override
	protected MenuType<MachineMenu> menuType() {
		return ProcessingContent.MENU;
	}

	@Override
	public int baseTime() {
		return TIME;
	}

	@Override
	public long baseEnergyPerTick() {
		return EU_PER_TICK;
	}

	@Override
	protected int[] inputSlots() {
		return ProcessingContent.INPUT_SLOTS;
	}

	@Override
	protected int outputSlot() {
		return ProcessingContent.OUTPUT_SLOT;
	}

	@Override
	protected int dischargeSlot() {
		return ProcessingContent.DISCHARGE_SLOT;
	}

	@Override
	protected int[] upgradeSlots() {
		return ProcessingContent.UPGRADE_SLOTS;
	}

	@Override
	protected boolean acceptsAutomated(int slot, ItemStack stack) {
		return level instanceof ServerLevel server && !Smelting.result(server, stack).isEmpty();
	}

	@Override
	public boolean oneInput() {
		return true;
	}

	@Override
	protected @Nullable Operation findOperation(ServerLevel level) {
		return operationFor(level, getItem(ProcessingContent.INPUT_SLOT));
	}

	@Override
	public @Nullable Operation operationFor(ServerLevel level, ItemStack input) {
		ItemStack result = Smelting.result(level, input);
		return result.isEmpty() ? null : new Operation(new int[] {1}, result, ItemStack.EMPTY, 0F);
	}
}

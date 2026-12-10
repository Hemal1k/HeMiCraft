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

/**
 * Destroys any item, with a 1 in 8 chance of scrap: 1 EU/t for 45 ticks. Items in
 * {@code #hemicraft:recycler_blacklist} are destroyed without a chance of scrap.
 */
public class RecyclerBlockEntity extends ProcessingMachineBlockEntity {
	public static final int CAPACITY = 100;
	public static final int TIME = 45;
	public static final long EU_PER_TICK = 1;
	public static final float SCRAP_CHANCE = 1F / 8F;

	public RecyclerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state, CAPACITY, EnergyTier.LV);
	}

	@Override
	public MachineLayout layout() {
		return ProcessingContent.RECYCLER_LAYOUT;
	}

	@Override
	protected MenuType<MachineMenu> menuType() {
		return ProcessingContent.RECYCLER_MENU;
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

	/** Scrap is the chance-based secondary output of an operation without a main result; it uses the only output. */
	@Override
	protected int secondarySlot() {
		return ProcessingContent.OUTPUT_SLOT;
	}

	@Override
	protected int dischargeSlot() {
		return ProcessingContent.DISCHARGE_SLOT;
	}

	@Override
	protected int[] upgradeSlots() {
		return ProcessingContent.RECYCLER_UPGRADE_SLOTS;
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
		if (input.isEmpty()) {
			return null;
		}
		float chance = input.is(ProcessingContent.RECYCLER_BLACKLIST) ? 0F : SCRAP_CHANCE;
		return new Operation(new int[] {1}, ItemStack.EMPTY, new ItemStack(ProcessingContent.SCRAP), chance);
	}
}

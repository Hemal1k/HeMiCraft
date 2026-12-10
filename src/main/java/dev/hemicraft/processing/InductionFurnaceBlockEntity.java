package dev.hemicraft.processing;

import dev.hemicraft.api.redstone.RedstoneInput;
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
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * MV furnace with two parallel lanes. It heats up while working (or while a redstone signal keeps it warm, at
 * 1 EU/t): an operation takes {@value #COLD_TIME} ticks cold and {@value #HOT_TIME} ticks at full heat.
 */
public class InductionFurnaceBlockEntity extends ProcessingMachineBlockEntity {
	public static final int CAPACITY = 10_000;
	public static final long EU_PER_TICK = 16;
	public static final int MAX_HEAT = 10_000;
	public static final int COLD_TIME = 375;
	public static final int HOT_TIME = 13;
	public static final int HEAT_GAIN = 10;
	public static final int HEAT_LOSS = 5;
	public static final long KEEP_WARM_EU = 1;

	private int heat;

	public InductionFurnaceBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state, CAPACITY, EnergyTier.MV);
	}

	public int heat() {
		return heat;
	}

	@Override
	public MachineLayout layout() {
		return ProcessingContent.INDUCTION_LAYOUT;
	}

	@Override
	protected MenuType<MachineMenu> menuType() {
		return ProcessingContent.INDUCTION_MENU;
	}

	@Override
	public int baseTime() {
		return COLD_TIME - (int) ((long) (COLD_TIME - HOT_TIME) * heat / MAX_HEAT);
	}

	@Override
	public long baseEnergyPerTick() {
		return EU_PER_TICK;
	}

	@Override
	protected int[] inputSlots() {
		return ProcessingContent.INDUCTION_INPUT_SLOTS;
	}

	@Override
	protected int outputSlot() {
		return ProcessingContent.INDUCTION_OUTPUT_SLOT;
	}

	@Override
	protected int dischargeSlot() {
		return ProcessingContent.INDUCTION_DISCHARGE_SLOT;
	}

	@Override
	protected int[] upgradeSlots() {
		return ProcessingContent.INDUCTION_UPGRADE_SLOTS;
	}

	@Override
	protected boolean acceptsAutomated(int slot, ItemStack stack) {
		return level instanceof ServerLevel server && !Smelting.result(server, stack).isEmpty();
	}

	/** Each lane smelts its own input; the second lane's result is the (always produced) secondary output. */
	@Override
	protected @Nullable Operation findOperation(ServerLevel level) {
		int[] slots = inputSlots();
		ItemStack first = Smelting.result(level, getItem(slots[0]));
		ItemStack second = Smelting.result(level, getItem(slots[1]));
		if (first.isEmpty() && second.isEmpty()) {
			return null;
		}
		return new Operation(new int[] {first.isEmpty() ? 0 : 1, second.isEmpty() ? 0 : 1}, first, second, 1F);
	}

	@Override
	protected void afterTick(ServerLevel level, boolean worked) {
		int before = heat;
		if (worked || (RedstoneInput.powered(level, worldPosition) && energy.consume(KEEP_WARM_EU))) {
			heat = Math.min(MAX_HEAT, heat + HEAT_GAIN);
		} else {
			heat = Math.max(0, heat - HEAT_LOSS);
		}
		if (heat != before && heat % 100 == 0) {
			setChanged();
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		heat = Math.clamp(input.getIntOr("heat", 0), 0, MAX_HEAT);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("heat", heat);
	}
}

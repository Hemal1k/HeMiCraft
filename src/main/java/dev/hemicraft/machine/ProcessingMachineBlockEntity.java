package dev.hemicraft.machine;

import dev.hemicraft.api.redstone.RedstoneInput;
import dev.hemicraft.api.energy.EnergyTier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Base of IC2-style processing machines: one or more inputs become outputs over {@link #baseTime()} ticks at
 * {@link #baseEnergyPerTick()} EU/t. Handles the battery slot, upgrades, ejector/pulling, redstone mode and the
 * {@code active} block state. Subclasses only decide what an input turns into ({@link #findOperation}).
 */
public abstract class ProcessingMachineBlockEntity extends MachineBlockEntity {

	/** Result of looking up the current inputs: how many of each input are used and what comes out. */
	public record Operation(int[] inputCounts, ItemStack result, ItemStack secondary, float secondaryChance) {
	}

	public enum RedstoneMode {
		/** Always works. */
		IGNORE,
		/** Works only with a redstone signal. */
		HIGH,
		/** Works only without a redstone signal. */
		LOW
	}

	private boolean inputsDirty = true;
	private @Nullable Operation operation;
	private int workTicks;
	private RedstoneMode redstoneMode = RedstoneMode.IGNORE;

	protected ProcessingMachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, long capacity, EnergyTier tier) {
		super(type, pos, state, capacity, tier, tier.packet(), EnergyTier.ULV, 0);
	}

	/** Processing time without upgrades, in ticks. */
	public abstract int baseTime();

	/** Energy use without upgrades, in EU/t. */
	public abstract long baseEnergyPerTick();

	/** Slots of the inputs, in the order {@link Operation#inputCounts()} refers to. */
	protected abstract int[] inputSlots();

	/** Slot of the main output. */
	protected abstract int outputSlot();

	/** Slot of the secondary output; by default the slot after the main output. */
	protected int secondarySlot() {
		return outputSlot() + 1;
	}

	protected abstract int dischargeSlot();

	/** What the current inputs produce, or null when nothing matches. Called only after an input changed. */
	protected abstract @Nullable Operation findOperation(ServerLevel level);

	/** Whether {@link #operationFor} tells what becomes of one input, so that a plant can do the work of this machine. */
	public boolean oneInput() {
		return false;
	}

	/** What {@code input} alone becomes. */
	public @Nullable Operation operationFor(ServerLevel level, ItemStack input) {
		return null;
	}

	/** Called once per completed operation (after the outputs were added). */
	protected void onOperationDone(ServerLevel level, Operation operation) {
	}

	/** Extra condition for working (the induction furnace's heat, for example). */
	protected boolean canWork(ServerLevel level) {
		return true;
	}

	/** Called every tick with whether the machine worked; heat-based machines override it. */
	protected void afterTick(ServerLevel level, boolean worked) {
	}

	public RedstoneMode redstoneMode() {
		return redstoneMode;
	}

	public int time() {
		return upgrades().time(baseTime());
	}

	public long energyPerTick() {
		return upgrades().energyPerTick(baseEnergyPerTick(), baseTime());
	}

	@Override
	public void setItem(int slot, ItemStack stack) {
		super.setItem(slot, stack);
		markSlotChanged(slot);
	}

	@Override
	public ItemStack removeItem(int slot, int amount) {
		ItemStack removed = super.removeItem(slot, amount);
		markSlotChanged(slot);
		return removed;
	}

	@Override
	public ItemStack removeItemNoUpdate(int slot) {
		ItemStack removed = super.removeItemNoUpdate(slot);
		markSlotChanged(slot);
		return removed;
	}

	@Override
	protected void onContentsChanged() {
		// Slot stacks may be changed in place (menus, the Transfer API); re-check on any change.
		inputsDirty = true;
		upgradesChanged();
	}

	private void markSlotChanged(int slot) {
		inputsDirty = true;
		for (int upgrade : upgradeSlots()) {
			if (upgrade == slot) {
				upgradesChanged();
			}
		}
	}

	@Override
	protected void tick(ServerLevel level) {
		ItemEnergy.discharge(this, dischargeSlot(), energy, energy.inputTier().packet());
		if (inputsDirty) {
			inputsDirty = false;
			Operation found = findOperation(level);
			// no operation yet: the first look after loading, which keeps the saved progress
			if (found == null || operation != null && (!ItemStack.isSameItemSameComponents(found.result(), operation.result())
					|| !ItemStack.isSameItemSameComponents(found.secondary(), operation.secondary()))) {
				workTicks = 0;
			}
			operation = found;
		}

		boolean worked = false;
		long perTick = energyPerTick();
		if (operation != null && redstoneAllows(level) && canWork(level) && outputsFit(operation) && energy.consume(perTick)) {
			worked = true;
			workTicks++;
			if (workTicks >= time()) {
				workTicks = 0;
				finish(level, operation);
			}
		}
		progress = operation == null ? 0 : Math.min(1000, workTicks * 1000 / Math.max(1, time()));
		rate = worked ? (int) (perTick * 10) : 0;
		mode = redstoneMode.ordinal();
		setActive(level, worked);
		afterTick(level, worked);
	}

	private boolean redstoneAllows(ServerLevel level) {
		return switch (redstoneMode) {
			case IGNORE -> true;
			case HIGH -> RedstoneInput.powered(level, worldPosition);
			case LOW -> !RedstoneInput.powered(level, worldPosition);
		};
	}

	private boolean outputsFit(Operation operation) {
		return fits(outputSlot(), operation.result()) && fits(secondarySlot(), operation.secondary());
	}

	private boolean fits(int slot, ItemStack stack) {
		ItemStack current = getItem(slot);
		if (stack.isEmpty() || current.isEmpty()) {
			return true;
		}
		return ItemStack.isSameItemSameComponents(current, stack)
			&& current.getCount() + stack.getCount() <= Math.min(current.getMaxStackSize(), getMaxStackSize());
	}

	private void finish(ServerLevel level, Operation operation) {
		int[] slots = inputSlots();
		for (int i = 0; i < slots.length && i < operation.inputCounts().length; i++) {
			ItemStack input = getItem(slots[i]);
			if (operation.inputCounts()[i] <= 0) {
				continue;
			}
			net.minecraft.world.item.ItemStackTemplate template = input.getItem().getCraftingRemainder(input);
			ItemStack remainder = template == null ? ItemStack.EMPTY : template.create();
			input.shrink(operation.inputCounts()[i]);
			if (input.isEmpty() && !remainder.isEmpty()) {
				items.set(slots[i], remainder);
			}
		}
		add(outputSlot(), operation.result());
		if (!operation.secondary().isEmpty() && level.getRandom().nextFloat() < operation.secondaryChance()) {
			add(secondarySlot(), operation.secondary());
		}
		onOperationDone(level, operation);
		inputsDirty = true;
		setChanged();
	}

	private void add(int slot, ItemStack stack) {
		ItemStack current = getItem(slot);
		if (stack.isEmpty()) {
			return;
		}
		if (current.isEmpty()) {
			items.set(slot, stack.copy());
		} else {
			current.grow(stack.getCount());
		}
	}

	@Override
	public boolean onButton(Player player, int id) {
		if (id == BUTTON_REDSTONE) {
			setRedstoneMode((redstoneMode.ordinal() + 1) % RedstoneMode.values().length);
			return true;
		}
		return false;
	}

	@Override
	public int comparatorLevel() {
		return operation == null ? 0 : 1 + 14 * workTicks / Math.max(1, time());
	}

	@Override
	public void saveSettings(ValueOutput output) {
		super.saveSettings(output);
		output.putInt("redstone_mode", redstoneMode.ordinal());
	}

	@Override
	public void loadSettings(ValueInput input) {
		super.loadSettings(input);
		input.getInt("redstone_mode").ifPresent(this::setRedstoneMode);
	}

	private void setRedstoneMode(int ordinal) {
		RedstoneMode[] modes = RedstoneMode.values();
		redstoneMode = modes[Math.clamp(ordinal, 0, modes.length - 1)];
		mode = redstoneMode.ordinal();
		setChanged();
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		workTicks = input.getIntOr("work_ticks", 0);
		RedstoneMode[] modes = RedstoneMode.values();
		redstoneMode = modes[Math.clamp(input.getIntOr("redstone_mode", 0), 0, modes.length - 1)];
		mode = redstoneMode.ordinal();
		inputsDirty = true;
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("work_ticks", workTicks);
		output.putInt("redstone_mode", redstoneMode.ordinal());
	}
}

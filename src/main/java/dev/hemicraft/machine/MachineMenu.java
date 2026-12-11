package dev.hemicraft.machine;

import org.jspecify.annotations.Nullable;
import dev.hemicraft.api.energy.EnergyTier;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** One menu class for all machines; the {@link MachineLayout} decides the slots. */
public class MachineMenu extends AbstractContainerMenu {
	public static final int INVENTORY_X = 8;
	public static final int INVENTORY_Y = 84;

	private final Container container;
	private final ContainerData data;
	private final MachineLayout layout;

	/** Client constructor: empty stand-ins that the server fills through slot and data sync. */
	public MachineMenu(MenuType<MachineMenu> type, int containerId, Inventory inventory, MachineLayout layout) {
		this(type, containerId, inventory, new SimpleContainer(layout.size()), new SimpleContainerData(MachineData.COUNT), layout);
	}

	public MachineMenu(MenuType<MachineMenu> type, int containerId, Inventory inventory, Container container, ContainerData data,
			MachineLayout layout) {
		super(type, containerId);
		checkContainerSize(container, layout.size());
		checkContainerDataCount(data, MachineData.COUNT);
		this.container = container;
		this.data = data;
		this.layout = layout;
		container.startOpen(inventory.player);
		for (int i = 0; i < layout.size(); i++) {
			MachineLayout.SlotSpec spec = layout.slots().get(i);
			addSlot(new MachineSlot(container, i, spec.x(), spec.y(), spec.kind()));
		}
		addStandardInventorySlots(inventory, INVENTORY_X, layout.inventoryY());
		addDataSlots(data);
	}

	public MachineLayout layout() {
		return layout;
	}

	public long stored() {
		return MachineData.join(data, MachineData.STORED_LO);
	}

	public long capacity() {
		return MachineData.join(data, MachineData.CAPACITY_LO);
	}

	public int progress() {
		return data.get(MachineData.PROGRESS);
	}

	public int rate() {
		return data.get(MachineData.RATE) & 0xFFFF | data.get(MachineData.RATE_HI) << 16;
	}

	public int mode() {
		return data.get(MachineData.MODE);
	}

	/** The voltage tier the machine can take while it gets more than that, else null. */
	public @Nullable EnergyTier overvoltage() {
		int tier = data.get(MachineData.OVERVOLTAGE);
		return tier == 0 ? null : EnergyTier.values()[tier - 1];
	}

	public int sides() {
		return data.get(MachineData.SIDES);
	}

	@Override
	public boolean clickMenuButton(Player player, int id) {
		if (id >= MachineBlockEntity.BUTTON_SIDES && id < MachineBlockEntity.BUTTON_SIDES + 12 && layout.sides()) {
			if (container instanceof MachineBlockEntity machine) {
				machine.cycleSide(id - MachineBlockEntity.BUTTON_SIDES);
			}
			return true;
		}
		if (container instanceof MachineBlockEntity machine) {
			return machine.onButton(player, id);
		}
		// Client stand-in: report the press as handled so the screen sends it to the server.
		return id == MachineBlockEntity.BUTTON_REDSTONE && layout.redstone() != null;
	}

	@Override
	public boolean stillValid(Player player) {
		return container.stillValid(player);
	}

	@Override
	public void removed(Player player) {
		super.removed(player);
		container.stopOpen(player);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		ItemStack original = stack.copy();
		int machineSlots = layout.size();
		if (index < machineSlots) {
			if (!moveItemStackTo(stack, machineSlots, slots.size(), true)) {
				return ItemStack.EMPTY;
			}
		} else {
			boolean moved = false;
			for (int i = 0; i < machineSlots && !stack.isEmpty(); i++) {
				if (slots.get(i).mayPlace(stack) && moveItemStackTo(stack, i, i + 1, false)) {
					moved = true;
				}
			}
			if (!moved) {
				return ItemStack.EMPTY;
			}
		}
		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		if (stack.getCount() == original.getCount()) {
			return ItemStack.EMPTY;
		}
		slot.onTake(player, stack);
		return original;
	}

	/** A machine slot that asks the container which items fit (clients use the same rules on their stand-in). */
	private static final class MachineSlot extends Slot {
		private final MachineLayout.SlotKind kind;

		MachineSlot(Container container, int index, int x, int y, MachineLayout.SlotKind kind) {
			super(container, index, x, y, switch (kind) {
				case INPUT -> Slot.Section.INPUT;
				case OUTPUT -> Slot.Section.RESULT;
				case FUEL, DISCHARGE -> Slot.Section.FUEL;
				case CHARGE, UPGRADE -> Slot.Section.EQUIPMENT;
			});
			this.kind = kind;
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			return switch (kind) {
				case OUTPUT -> false;
				case CHARGE, DISCHARGE -> ItemEnergy.isEnergyItem(stack);
				case UPGRADE -> stack.getItem() instanceof UpgradeItem;
				default -> container instanceof MachineBlockEntity machine ? machine.canPlaceItem(getContainerSlot(), stack) : true;
			};
		}

		@Override
		public int getMaxStackSize() {
			return kind == MachineLayout.SlotKind.CHARGE || kind == MachineLayout.SlotKind.DISCHARGE ? 1 : super.getMaxStackSize();
		}
	}
}

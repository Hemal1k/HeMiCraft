package dev.hemicraft.backpack;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Backpack menu (ADR-0038): the storage, the player's inventory and a column of modules beside them. */
public class BackpackMenu extends AbstractContainerMenu {
	public static final int WIDTH = 176;
	/** Left edge of the module column. */
	public static final int MODULES_X = WIDTH + 3;
	public static final int STORAGE_Y = 18;

	private final Container container;
	private final BackpackTier tier;

	/** Client constructor: an empty stand-in that the server fills through slot sync. */
	public BackpackMenu(BackpackTier tier, int containerId, Inventory inventory) {
		this(tier, containerId, inventory, new SimpleContainer(BackpackContainer.STORAGE + tier.slots()));
	}

	public BackpackMenu(BackpackTier tier, int containerId, Inventory inventory, Container container) {
		super(BackpackContent.MENUS.get(tier), containerId);
		this.tier = tier;
		this.container = container;
		for (int i = 0; i < tier.modules; i++) {
			addSlot(new ModuleSlot(i, MODULES_X + 5, 6 + i * 18));
		}
		for (int i = 0; i < tier.slots(); i++) {
			addSlot(new StorageSlot(BackpackContainer.STORAGE + i, 8 + i % 9 * 18, STORAGE_Y + i / 9 * 18));
		}
		addStandardInventorySlots(inventory, 8, inventoryY(tier));
	}

	public static int inventoryY(BackpackTier tier) {
		return STORAGE_Y + tier.rows * 18 + 14;
	}

	public BackpackTier tier() {
		return tier;
	}

	public Container container() {
		return container;
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		ItemStack original = stack.copy();
		int own = tier.modules + tier.slots();
		boolean moved = index < own ? moveItemStackTo(stack, own, slots.size(), true)
			: moveItemStackTo(stack, 0, own, false);
		if (!moved) {
			return ItemStack.EMPTY;
		}
		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		return original;
	}

	@Override
	public boolean stillValid(Player player) {
		return container.stillValid(player);
	}

	private final class ModuleSlot extends Slot {
		ModuleSlot(int slot, int x, int y) {
			super(BackpackMenu.this.container, slot, x, y, Slot.Section.EQUIPMENT);
		}

		/** One of each kind. */
		@Override
		public boolean mayPlace(ItemStack stack) {
			if (!(stack.getItem() instanceof BackpackModuleItem)) {
				return false;
			}
			for (int i = 0; i < tier.modules; i++) {
				if (i != getContainerSlot() && container.getItem(i).is(stack.getItem())) {
					return false;
				}
			}
			return true;
		}

		@Override
		public int getMaxStackSize() {
			return 1;
		}
	}

	private final class StorageSlot extends Slot {
		StorageSlot(int slot, int x, int y) {
			super(BackpackMenu.this.container, slot, x, y, Slot.Section.CONTAINER);
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			return BackpackContainer.stores(stack);
		}
	}
}

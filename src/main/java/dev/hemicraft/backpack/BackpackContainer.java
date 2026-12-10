package dev.hemicraft.backpack;

import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

/**
 * The contents of one backpack stack: the modules in the first {@link BackpackTier#MAX_MODULES} slots, then the storage.
 * Every change is written back to the stack at once.
 */
public final class BackpackContainer extends SimpleContainer {
	static final int STORAGE = BackpackTier.MAX_MODULES;

	private final ItemStack backpack;
	private boolean loading = true;

	private BackpackContainer(ItemStack backpack, BackpackTier tier) {
		super(STORAGE + tier.slots());
		this.backpack = backpack;
		NonNullList<ItemStack> items = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
		backpack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(items);
		for (int slot = 0; slot < items.size(); slot++) {
			setItem(slot, items.get(slot));
		}
		loading = false;
	}

	/** The contents of {@code backpack}; while its owner has it open, the very container they look at. */
	public static BackpackContainer of(ItemStack backpack, Player owner) {
		if (owner.containerMenu instanceof BackpackMenu menu && menu.container() instanceof BackpackContainer open && open.backpack == backpack) {
			return open;
		}
		return new BackpackContainer(backpack, ((BackpackItem) backpack.getItem()).backpackTier());
	}

	@Override
	public void setChanged() {
		super.setChanged();
		if (!loading) {
			backpack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(getItems()));
		}
	}

	boolean has(BackpackModule module) {
		for (int slot = 0; slot < STORAGE; slot++) {
			if (getItem(slot).getItem() instanceof BackpackModuleItem item && item.module() == module) {
				return true;
			}
		}
		return false;
	}

	/** Whether {@code stack} may be stored: no backpacks or other filled boxes. */
	public static boolean stores(ItemStack stack) {
		return stack.getItem().canFitInsideContainerItems();
	}

	/** Puts {@code stack} into the storage, onto equal items first, and returns what did not fit. */
	public ItemStack store(ItemStack stack) {
		ItemStack rest = stack.copy();
		if (!stores(rest)) {
			return rest;
		}
		for (int pass = 0; pass < 2; pass++) {
			for (int slot = STORAGE; slot < getContainerSize() && !rest.isEmpty(); slot++) {
				ItemStack held = getItem(slot);
				if (pass == 0 && ItemStack.isSameItemSameComponents(held, rest)) {
					int moved = Math.min(rest.getCount(), held.getMaxStackSize() - held.getCount());
					held.grow(moved);
					rest.shrink(moved);
				} else if (pass == 1 && held.isEmpty()) {
					setItem(slot, rest.split(rest.getMaxStackSize()));
				}
			}
		}
		setChanged();
		return rest;
	}

	/** Open as long as the backpack stays with the player. */
	@Override
	public boolean stillValid(Player player) {
		return carries(player, backpack);
	}

	static boolean carries(Player player, ItemStack backpack) {
		Inventory inventory = player.getInventory();
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			if (inventory.getItem(slot) == backpack) {
				return !backpack.isEmpty();
			}
		}
		return false;
	}
}

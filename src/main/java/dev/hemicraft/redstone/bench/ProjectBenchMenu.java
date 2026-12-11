package dev.hemicraft.redstone.bench;

import dev.hemicraft.redstone.RedstoneContent;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Project bench menu (ADR-0034). Menu slots: 0–8 grid, 9 result, 10–27 store, then the player inventory. Taking the
 * result uses one of each grid ingredient, preferring an equal item from the store, so the pattern stays in the grid
 * while the store has stock. Only the server knows recipes: it recomputes the result when the grid changes and the
 * result slot syncs like any other slot.
 */
public class ProjectBenchMenu extends PatternMenu {
	public static final int STORE_START = RESULT + 1;
	public static final int PLAYER_START = STORE_START + ProjectBenchBlockEntity.STORAGE;
	public static final int PLAYER_END = PLAYER_START + 36;
	public static final int STORE_Y = 76;
	public static final int INVENTORY_Y = 126;
	public static final int HEIGHT = INVENTORY_Y + 82;

	private final Container bench;

	/** Client constructor: an empty stand-in that the server fills through slot sync. */
	public ProjectBenchMenu(int containerId, Inventory inventory) {
		this(containerId, inventory, new SimpleContainer(ProjectBenchBlockEntity.SIZE));
	}

	public ProjectBenchMenu(int containerId, Inventory inventory, Container bench) {
		super(RedstoneContent.PROJECT_BENCH_MENU, containerId, inventory, bench);
		checkContainerSize(bench, ProjectBenchBlockEntity.SIZE);
		this.bench = bench;
		bench.startOpen(player);
		addGrid(30, 17, 124, 35);
		for (int row = 0; row < 2; row++) {
			for (int column = 0; column < 9; column++) {
				addSlot(new Slot(bench, ProjectBenchBlockEntity.GRID + column + row * 9, 8 + column * 18, STORE_Y + row * 18, Slot.Section.CONTAINER));
			}
		}
		addStandardInventorySlots(inventory, 8, INVENTORY_Y);
	}

	@Override
	protected boolean useSpare(ItemStack pattern) {
		for (int slot = ProjectBenchBlockEntity.GRID; slot < ProjectBenchBlockEntity.SIZE; slot++) {
			if (ItemStack.isSameItemSameComponents(bench.getItem(slot), pattern)) {
				bench.removeItem(slot, 1);
				return true;
			}
		}
		return false;
	}

	/** Puts a stack into the store and returns what did not fit. */
	@Override
	protected ItemStack putAway(ItemStack stack) {
		for (int slot = ProjectBenchBlockEntity.GRID; slot < ProjectBenchBlockEntity.SIZE && !stack.isEmpty(); slot++) {
			ItemStack held = bench.getItem(slot);
			if (held.isEmpty()) {
				bench.setItem(slot, stack);
				return ItemStack.EMPTY;
			}
			if (ItemStack.isSameItemSameComponents(held, stack)) {
				int moved = Math.min(stack.getCount(), held.getMaxStackSize() - held.getCount());
				held.grow(moved);
				stack.shrink(moved);
			}
		}
		return stack;
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		ItemStack original = stack.copy();
		if (index == RESULT) {
			return quickMoveResult(PLAYER_START, PLAYER_END);
		}
		boolean moved = index < PLAYER_START ? moveItemStackTo(stack, PLAYER_START, PLAYER_END, true)
			: moveItemStackTo(stack, STORE_START, PLAYER_START, false);
		if (!moved) {
			return ItemStack.EMPTY;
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

	@Override
	public boolean stillValid(Player player) {
		return bench.stillValid(player);
	}

	@Override
	public void removed(Player player) {
		super.removed(player);
		bench.stopOpen(player);
	}
}

package dev.hemicraft.redstone.bench;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Prediction;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import org.jspecify.annotations.Nullable;

/**
 * A crafting grid that keeps its pattern while there are spare ingredients. Menu slots: 0-8 grid, 9 result. Only the server knows
 * recipes: it recomputes the result when the grid changes and the result slot syncs like any other slot.
 */
public abstract class PatternMenu extends AbstractContainerMenu {
	public static final int GRID = 9;
	public static final int RESULT = GRID;

	protected final Container grid;
	protected final Player player;
	private final ResultContainer result = new ResultContainer();
	private final List<ItemStack> lastGrid = new ArrayList<>();
	private @Nullable RecipeHolder<CraftingRecipe> lastRecipe;

	/** @param grid its first nine slots are the grid */
	protected PatternMenu(@Nullable MenuType<?> type, int containerId, Inventory inventory, Container grid) {
		super(type, containerId);
		this.grid = grid;
		this.player = inventory.player;
	}

	protected final void addGrid(int x, int y, int resultX, int resultY) {
		for (int slot = 0; slot < GRID; slot++) {
			addSlot(new Slot(grid, slot, x + slot % 3 * 18, y + slot / 3 * 18, Slot.Section.INPUT));
		}
		addSlot(new ResultSlot(resultX, resultY));
	}

	/** Uses up one item equal to {@code pattern} from outside of the grid, if there is one. */
	protected abstract boolean useSpare(ItemStack pattern);

	/** Puts what is left of an ingredient away and returns what did not fit. */
	protected abstract ItemStack putAway(ItemStack stack);

	/** The server checks the grid every time it syncs the menu (after clicks and every tick). */
	@Override
	public void broadcastChanges() {
		if (player.level() instanceof ServerLevel level) {
			updateResult(level, false);
		}
		super.broadcastChanges();
	}

	private void updateResult(ServerLevel level, boolean force) {
		boolean same = lastGrid.size() == GRID;
		for (int slot = 0; same && slot < GRID; slot++) {
			same = ItemStack.matches(lastGrid.get(slot), grid.getItem(slot));
		}
		if (same && !force) {
			return;
		}
		lastGrid.clear();
		for (int slot = 0; slot < GRID; slot++) {
			lastGrid.add(grid.getItem(slot).copy());
		}
		CraftingInput input = input().input();
		result.setItem(0, recipe(level).map(holder -> holder.value().assemble(input)).orElse(ItemStack.EMPTY));
	}

	private CraftingInput.Positioned input() {
		NonNullList<ItemStack> items = NonNullList.withSize(GRID, ItemStack.EMPTY);
		for (int slot = 0; slot < GRID; slot++) {
			items.set(slot, grid.getItem(slot));
		}
		return CraftingInput.ofPositioned(3, 3, items);
	}

	private Optional<RecipeHolder<CraftingRecipe>> recipe(ServerLevel level) {
		CraftingInput input = input().input();
		if (input.isEmpty()) {
			return Optional.empty();
		}
		Optional<RecipeHolder<CraftingRecipe>> recipe = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, level, lastRecipe);
		recipe.ifPresent(holder -> lastRecipe = holder);
		return recipe;
	}

	/** Uses up one set of ingredients for a result the player just took, then shows the next result. */
	private void craft(ServerLevel level, Player crafter) {
		Optional<RecipeHolder<CraftingRecipe>> recipe = recipe(level);
		if (recipe.isEmpty()) {
			return;
		}
		CraftingInput.Positioned positioned = input();
		CraftingInput input = positioned.input();
		NonNullList<ItemStack> remainders = recipe.get().value().getRemainingItems(input);
		for (int y = 0; y < input.height(); y++) {
			for (int x = 0; x < input.width(); x++) {
				int slot = x + positioned.left() + (y + positioned.top()) * 3;
				ItemStack pattern = grid.getItem(slot);
				if (pattern.isEmpty()) {
					continue;
				}
				if (!useSpare(pattern)) {
					grid.removeItem(slot, 1);
				}
				ItemStack remainder = remainders.get(x + y * input.width()).copy();
				if (remainder.isEmpty()) {
					continue;
				}
				if (grid.getItem(slot).isEmpty()) {
					grid.setItem(slot, remainder);
				} else {
					remainder = putAway(remainder);
					if (!remainder.isEmpty() && !crafter.getInventory().add(remainder)) {
						crafter.drop(remainder, false, Prediction.SERVER_ONLY);
					}
				}
			}
		}
		grid.setChanged();
		updateResult(level, true);
	}

	/** Shift-click on the result. */
	protected ItemStack quickMoveResult(int from, int to) {
		Slot slot = slots.get(RESULT);
		ItemStack stack = slot.getItem();
		ItemStack original = stack.copy();
		if (!moveItemStackTo(stack, from, to, true)) {
			return ItemStack.EMPTY;
		}
		if (!stack.isEmpty() && !player.level().isClientSide() && !player.getInventory().add(stack.copy())) {
			player.drop(stack.copy(), false, Prediction.SERVER_ONLY);
		}
		slot.set(ItemStack.EMPTY);
		slot.onTake(player, original);
		return original;
	}

	@Override
	public boolean canTakeItemForPickAll(ItemStack carried, Slot slot) {
		return slot.index != RESULT && super.canTakeItemForPickAll(carried, slot);
	}

	/** Shows the result; taking it crafts. */
	private final class ResultSlot extends Slot {
		ResultSlot(int x, int y) {
			super(result, 0, x, y, Slot.Section.RESULT);
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			return false;
		}

		@Override
		public void onTake(Player taker, ItemStack stack) {
			stack.onCraftedBy(taker, stack.getCount());
			if (taker.level() instanceof ServerLevel level) {
				craft(level, taker);
			}
			super.onTake(taker, stack);
		}
	}
}

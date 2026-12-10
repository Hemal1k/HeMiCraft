package dev.hemicraft.backpack;

import dev.hemicraft.energy.item.BatteryItem;
import dev.hemicraft.energy.item.ElectricItem;
import dev.hemicraft.tools.EnergyPackItem;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;

/** What the modules of a carried backpack do. */
public final class BackpackModules {
	/** Ticks between two runs. */
	public static final int INTERVAL = 10;
	public static final double MAGNET_RANGE = 7.0;
	/** EU per item stack pulled, per press, per meal and per stack sorted. */
	static final long COST = 5;

	private BackpackModules() {
	}

	public static void run(ItemStack stack, BackpackItem item, ServerLevel level, Player player) {
		BackpackContainer contents = BackpackContainer.of(stack, player);
		if (contents.has(BackpackModule.MAGNET) && !player.isShiftKeyDown() && !player.isSpectator()) {
			pull(stack, item, level, player);
		}
		if (contents.has(BackpackModule.SORTING)) {
			sort(stack, item, contents, player);
		}
		if (contents.has(BackpackModule.COMPACTING)) {
			// one slot at a time, a different one every run: looking up recipes for all of them would be slow
			int slots = contents.getContainerSize() - BackpackContainer.STORAGE;
			int start = (int) (level.getGameTime() / INTERVAL % slots);
			for (int i = 0; i < slots; i++) {
				int slot = BackpackContainer.STORAGE + (start + i) % slots;
				if (contents.getItem(slot).getCount() >= 9) {
					compact(stack, item, contents, level, slot);
					break;
				}
			}
		}
		if (contents.has(BackpackModule.FEEDING)) {
			feed(stack, item, contents, level, player);
		}
		if (contents.has(BackpackModule.CHARGING)) {
			for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
				charge(stack, item, player.getInventory().getItem(slot));
			}
		}
	}

	private static void pull(ItemStack stack, BackpackItem item, ServerLevel level, Player player) {
		for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(MAGNET_RANGE),
				e -> e.isAlive() && !e.hasPickUpDelay())) {
			if (entity.distanceToSqr(player) > 1 && !item.tryUseEnergy(stack, COST)) {
				return;
			}
			entity.setPos(player.getX(), player.getY(), player.getZ());
		}
	}

	private static void sort(ItemStack stack, BackpackItem item, BackpackContainer contents, Player player) {
		List<ItemStack> inventory = player.getInventory().getNonEquipmentItems();
		for (int slot = Inventory.getSelectionSize(); slot < inventory.size(); slot++) {
			ItemStack carried = inventory.get(slot);
			if (carried.isEmpty() || !holds(contents, carried)) {
				continue;
			}
			if (item.getStoredEnergy(stack) < COST) {
				return;
			}
			ItemStack rest = contents.store(carried);
			if (rest.getCount() < carried.getCount()) {
				item.tryUseEnergy(stack, COST);
				carried.setCount(rest.getCount());
			}
		}
	}

	private static boolean holds(BackpackContainer contents, ItemStack wanted) {
		for (int slot = BackpackContainer.STORAGE; slot < contents.getContainerSize(); slot++) {
			if (ItemStack.isSameItemSameComponents(contents.getItem(slot), wanted)) {
				return true;
			}
		}
		return false;
	}

	/** Presses nine of the items in {@code slot} into one, if that one can be crafted back into nine. */
	static void compact(ItemStack stack, BackpackItem item, BackpackContainer contents, ServerLevel level, int slot) {
		ItemStack held = contents.getItem(slot);
		ItemStack one = held.copyWithCount(1);
		ItemStack pressed = craft(level, CraftingInput.of(3, 3, Collections.nCopies(9, one)));
		if (pressed.getCount() != 1) {
			return;
		}
		ItemStack back = craft(level, CraftingInput.of(1, 1, List.of(pressed)));
		if (back.getCount() != 9 || !ItemStack.isSameItemSameComponents(back, one)) {
			return;
		}
		int times = held.getCount() / 9;
		ItemStack result = pressed.copyWithCount(times);
		if (!item.tryUseEnergy(stack, COST)) {
			return;
		}
		contents.removeItem(slot, times * 9);
		ItemStack rest = contents.store(result);
		if (!rest.isEmpty()) {
			// no room: undo what did not fit
			contents.getItem(slot).grow(rest.getCount() * 9);
			contents.setChanged();
		}
	}

	private static ItemStack craft(ServerLevel level, CraftingInput input) {
		return level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, level).map(recipe -> recipe.value().assemble(input))
			.orElse(ItemStack.EMPTY);
	}

	/** Eats as soon as nothing of the food would be wasted. */
	private static void feed(ItemStack stack, BackpackItem item, BackpackContainer contents, ServerLevel level, Player player) {
		int hunger = 20 - player.getFoodData().getFoodLevel();
		if (hunger <= 0) {
			return;
		}
		for (int slot = BackpackContainer.STORAGE; slot < contents.getContainerSize(); slot++) {
			ItemStack meal = contents.getItem(slot);
			FoodProperties food = meal.get(DataComponents.FOOD);
			Consumable consumable = meal.get(DataComponents.CONSUMABLE);
			// food with an effect is left for the player to decide
			if (food == null || food.nutrition() > hunger || consumable == null || !consumable.onConsumeEffects().isEmpty()) {
				continue;
			}
			if (!item.tryUseEnergy(stack, COST)) {
				return;
			}
			ItemStack eaten = meal.copyWithCount(1);
			contents.removeItem(slot, 1);
			ItemStack left = eaten.finishUsingItem(level, player);
			if (!left.isEmpty() && !(left = contents.store(left)).isEmpty()) {
				player.getInventory().placeItemBackInInventory(left, net.minecraft.util.Prediction.SERVER_ONLY);
			}
			return;
		}
	}

	private static void charge(ItemStack backpack, BackpackItem item, ItemStack target) {
		if (!(target.getItem() instanceof ElectricItem electric) || electric instanceof BatteryItem || electric instanceof EnergyPackItem
				|| electric instanceof BackpackItem) {
			return;
		}
		long packet = Math.min(item.tier().packet(), electric.tier().packet()) * INTERVAL;
		long amount = Math.min(packet, Math.min(electric.capacity() - electric.getStoredEnergy(target), item.getStoredEnergy(backpack)));
		if (amount > 0) {
			item.setStoredEnergy(backpack, item.getStoredEnergy(backpack) - amount);
			electric.setStoredEnergy(target, electric.getStoredEnergy(target) + amount);
		}
	}
}

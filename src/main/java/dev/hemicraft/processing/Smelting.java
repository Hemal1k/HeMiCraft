package dev.hemicraft.processing;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;

/** Vanilla furnace recipe lookup shared by the electric and induction furnaces. */
final class Smelting {
	private Smelting() {
	}

	/** Smelting result of one item of {@code input}, or empty. */
	static ItemStack result(ServerLevel level, ItemStack input) {
		if (input.isEmpty()) {
			return ItemStack.EMPTY;
		}
		SingleRecipeInput recipeInput = new SingleRecipeInput(input);
		return level.recipeAccess().getRecipeFor(RecipeType.SMELTING, recipeInput, level)
			.map(holder -> holder.value().assemble(recipeInput))
			.orElse(ItemStack.EMPTY);
	}
}

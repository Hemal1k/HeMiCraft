package dev.hemicraft.client.compat;

import java.util.function.BiPredicate;
import java.util.function.Predicate;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * Viewer-neutral hooks a running recipe viewer installs, so machine screens and client GameTests can open its screens
 * without its API. Both return false while no viewer is running.
 */
public final class RecipeViewerHooks {
	/** Opens the recipe screen of one category by id. */
	public static volatile Predicate<Identifier> showCategory = id -> false;
	/** Opens the recipes (false) or uses (true) of an item. */
	public static volatile BiPredicate<ItemStack, Boolean> showItem = (stack, uses) -> false;

	private RecipeViewerHooks() {
	}
}

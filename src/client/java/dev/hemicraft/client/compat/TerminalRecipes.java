package dev.hemicraft.client.compat;

import dev.hemicraft.HeMiCraft;
import dev.hemicraft.logistics.terminal.TerminalMenu;
import dev.hemicraft.logistics.terminal.TerminalPackets.Recipe;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Lays recipes of JEI and REI out in a storage terminal, with the items there are most of. */
public final class TerminalRecipes {
	public static final String MISSING = "gui." + HeMiCraft.MOD_ID + ".terminal.missing";

	/** @param missing the cells nothing was found for */
	public record Layout(List<ItemVariant> grid, List<Integer> missing) {
		public void send(TerminalMenu menu) {
			ClientPlayNetworking.send(new Recipe(menu.containerId, grid));
		}
	}

	private TerminalRecipes() {
	}

	/** @param cells what may lie in each of the nine cells */
	public static Layout choose(TerminalMenu menu, List<List<ItemStack>> cells) {
		Map<ItemVariant, Long> left = new HashMap<>(menu.contents);
		for (Slot slot : menu.slots) {
			if (slot.index != TerminalMenu.RESULT && slot.hasItem()) {
				left.merge(ItemVariant.of(slot.getItem()), (long) slot.getItem().getCount(), Long::sum);
			}
		}
		List<ItemVariant> grid = new ArrayList<>();
		List<Integer> missing = new ArrayList<>();
		for (int cell = 0; cell < Math.min(TerminalMenu.GRID, cells.size()); cell++) {
			ItemVariant best = cells.get(cell).isEmpty() ? null : best(left, cells.get(cell));
			if (best != null) {
				left.merge(best, -1L, Long::sum);
			} else if (!cells.get(cell).isEmpty()) {
				missing.add(cell);
			}
			grid.add(best == null ? ItemVariant.blank() : best);
		}
		return new Layout(grid, missing);
	}

	private static @Nullable ItemVariant best(Map<ItemVariant, Long> left, List<ItemStack> options) {
		ItemVariant best = null;
		long most = 0;
		for (Map.Entry<ItemVariant, Long> entry : left.entrySet()) {
			if (entry.getValue() > most && options.stream().anyMatch(option -> fits(option, entry.getKey()))) {
				best = entry.getKey();
				most = entry.getValue();
			}
		}
		return best;
	}

	/** A plain item stands for all of its kind, charged or worn; a potion only for itself. */
	private static boolean fits(ItemStack option, ItemVariant variant) {
		return option.getComponentsPatch().isEmpty() ? option.is(variant.getItem()) : variant.matches(option);
	}
}

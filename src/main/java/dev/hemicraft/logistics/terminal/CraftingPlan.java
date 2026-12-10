package dev.hemicraft.logistics.terminal;

import dev.hemicraft.logistics.crafting.AutoCrafterBlockEntity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * What the crafters of a network have to do to make something (ADR-0069): what is stored is used first, what is missing
 * is crafted if a crafter knows how, down to {@link #DEPTH} levels of sub-recipes. Steps come in the order they must run.
 */
final class CraftingPlan {
	static final int DEPTH = 12;

	record Step(BlockPos crafter, int times) {
	}

	final List<Step> steps = new ArrayList<>();
	final Map<ItemVariant, Long> missing = new LinkedHashMap<>();
	private final ServerLevel level;
	private final TerminalNetwork network;
	private final Map<ItemVariant, Long> stock;
	private final Set<ItemVariant> path = new HashSet<>();

	private CraftingPlan(ServerLevel level, TerminalNetwork network) {
		this.level = level;
		this.network = network;
		this.stock = new HashMap<>(network.contents());
	}

	/** {@code amount} more of {@code wanted}, made by the crafters whatever is stored. */
	static CraftingPlan of(ServerLevel level, TerminalNetwork network, ItemVariant wanted, long amount) {
		CraftingPlan plan = new CraftingPlan(level, network);
		plan.craft(wanted, amount, 0);
		return plan;
	}

	boolean possible() {
		return missing.isEmpty() && !steps.isEmpty();
	}

	private void need(ItemVariant variant, long amount, int depth) {
		long have = stock.getOrDefault(variant, 0L);
		long used = Math.min(have, amount);
		stock.put(variant, have - used);
		if (amount > used) {
			craft(variant, amount - used, depth);
		}
	}

	private void craft(ItemVariant variant, long amount, int depth) {
		AutoCrafterBlockEntity crafter = network.crafterFor(variant);
		AutoCrafterBlockEntity.Pattern pattern = crafter == null ? null : crafter.pattern(level);
		if (pattern == null || depth > DEPTH || !path.add(variant)) {
			missing.merge(variant, amount, Long::sum);
			return;
		}
		int each = pattern.result().getCount();
		long times = (amount + each - 1) / each;
		for (Map.Entry<ItemVariant, Integer> ingredient : pattern.ingredients().entrySet()) {
			need(ingredient.getKey(), ingredient.getValue() * times, depth + 1);
		}
		path.remove(variant);
		steps.add(new Step(crafter.getBlockPos(), (int) Math.min(times, Integer.MAX_VALUE)));
		stock.merge(variant, times * each - amount, Long::sum);
	}
}

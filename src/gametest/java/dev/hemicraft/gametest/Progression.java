package dev.hemicraft.gametest;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;

/** What the world gives and what tools and machines make outside of recipes, for {@link ProgressionGameTest}. */
final class Progression {
	/** Gives {@code gives} once all of {@code needs} can be had. */
	record Source(Set<Item> needs, Set<Item> gives) {
	}

	private Progression() {
	}

	/** Found in the world: ores (with and without silk touch), trees, stone. */
	static Set<Item> world() {
		return items("""
			tin_ore deepslate_tin_ore raw_tin silver_ore deepslate_silver_ore raw_silver lead_ore deepslate_lead_ore raw_lead
			uranium_ore deepslate_uranium_ore raw_uranium ruby_ore deepslate_ruby_ore ruby sapphire_ore deepslate_sapphire_ore sapphire
			peridot_ore deepslate_peridot_ore peridot electrotine_ore deepslate_electrotine_ore electrotine_dust
			volcanic_basalt_ruby_ore volcanic_basalt_sapphire_ore volcanic_basalt_peridot_ore volcanic_basalt_electrotine_ore
			volcanic_basalt_gold_ore volcanic_basalt_diamond_ore
			rubber_log rubber_leaves rubber_sapling stripped_rubber_log stripped_rubber_wood marble volcanic_basalt volcanic_basalt_cobble
			oil_bucket
			""");
	}

	static List<Source> sources() {
		return List.of(
			source("treetap rubber_log", "sticky_resin"),
			source("recycler", "scrap"),
			source("cobblestone_pipe", "facade"), // FacadeRecipe: a pipe and any full block
			source("mass_fabricator", "uu_matter"),
			source("canning_machine tin_can", "filled_tin_can"),
			source("refinery oil_bucket", "fuel_bucket"),
			source("nuclear_reactor uranium_fuel_rod", "depleted_uranium_fuel_rod"),
			source("nuclear_reactor dual_uranium_fuel_rod", "depleted_dual_uranium_fuel_rod"),
			source("nuclear_reactor quad_uranium_fuel_rod", "depleted_quad_uranium_fuel_rod"),
			source("nuclear_reactor mox_fuel_rod", "depleted_mox_fuel_rod"),
			source("nuclear_reactor dual_mox_fuel_rod", "depleted_dual_mox_fuel_rod"),
			source("nuclear_reactor quad_mox_fuel_rod", "depleted_quad_mox_fuel_rod"));
	}

	/** Not meant to be made. */
	static Set<Item> unobtainable() {
		Set<Item> items = new java.util.HashSet<>(items("creative_generator derelict_machine screwdriver redstone_engine"));
		// inverted lamps and fixtures are no longer made (ADR-0067)
		BuiltInRegistries.ITEM.keySet().stream().filter(id -> id.getNamespace().equals("hemicraft") && id.getPath().contains("_inverted_"))
			.forEach(id -> items.add(BuiltInRegistries.ITEM.getValue(id)));
		return items;
	}

	static Set<Item> items(String ids) {
		return ids.lines().flatMap(line -> Arrays.stream(line.trim().split(" +"))).filter(id -> !id.isEmpty())
			.map(id -> BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath("hemicraft", id))
				.orElseThrow(() -> new IllegalArgumentException("no item " + id)))
			.collect(Collectors.toSet());
	}

	static Source source(String needs, String gives) {
		return new Source(items(needs), items(gives));
	}
}

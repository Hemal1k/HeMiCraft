package dev.hemicraft.datagen;

import dev.hemicraft.HeMiCraft;
import dev.hemicraft.core.item.CoreItems;
import dev.hemicraft.energy.EnergyContent;
import dev.hemicraft.energy.cable.CableType;
import dev.hemicraft.materials.Materials;
import dev.hemicraft.processing.ProcessingContent;
import dev.hemicraft.village.Engineer;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.TradeCost;
import net.minecraft.world.item.trading.TradeSet;
import net.minecraft.world.item.trading.VillagerTrade;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;

/** What the engineer buys and sells. */
final class HCTrades {
	private record Deal(int level, String name, ItemLike wants, int cost, ItemLike gives, int count, int uses, int xp) {
		ResourceKey<VillagerTrade> key() {
			return ResourceKey.create(Registries.VILLAGER_TRADE, HeMiCraft.id("engineer/" + level + "/" + name));
		}
	}

	private HCTrades() {
	}

	private static List<Deal> deals() {
		return List.of(
			buy(1, "tin", Materials.TIN.ingot, 12, 2), buy(1, "rubber", Materials.RUBBER, 20, 2),
			sell(1, "cable", EnergyContent.CABLES.get(CableType.COPPER), 8, 1, 1),
			buy(2, "refined_iron", Materials.REFINED_IRON.ingot, 6, 10), sell(2, "circuit", ProcessingContent.ELECTRONIC_CIRCUIT, 1, 3, 5),
			sell(2, "gear", Materials.IRON.gear, 2, 3, 5),
			buy(3, "silicon", Materials.SILICON, 10, 20), sell(3, "battery", EnergyContent.RE_BATTERY, 1, 5, 10),
			sell(3, "wrench", CoreItems.WRENCH, 1, 6, 10),
			buy(4, "lead", Materials.LEAD.ingot, 8, 30), sell(4, "casing", ProcessingContent.MACHINE_CASING, 1, 7, 15),
			sell(4, "alloy", ProcessingContent.ADVANCED_ALLOY, 1, 8, 15),
			sell(5, "advanced_circuit", ProcessingContent.ADVANCED_CIRCUIT, 1, 16, 30), sell(5, "crystal", EnergyContent.ENERGY_CRYSTAL, 1, 28, 30));
	}

	private static Deal buy(int level, String name, ItemLike item, int count, int xp) {
		return new Deal(level, "buy_" + name, item, count, Items.EMERALD, 1, 16, xp);
	}

	private static Deal sell(int level, String name, ItemLike item, int count, int emeralds, int xp) {
		return new Deal(level, "sell_" + name, Items.EMERALD, emeralds, item, count, 12, xp);
	}

	static void trades(BootstrapContext<VillagerTrade> context) {
		for (Deal deal : deals()) {
			context.register(deal.key(), VillagerTrade.builder(new TradeCost(deal.wants, deal.cost),
				new ItemStackTemplate(deal.gives.asItem(), deal.count), deal.uses, deal.xp, 0.05F).build());
		}
	}

	static void sets(BootstrapContext<TradeSet> context) {
		for (int level = 1; level <= Engineer.LEVELS; level++) {
			List<Holder<VillagerTrade>> trades = new ArrayList<>();
			for (Deal deal : deals()) {
				if (deal.level == level) {
					trades.add(context.lookup(Registries.VILLAGER_TRADE).getOrThrow(deal.key()));
				}
			}
			context.register(Engineer.trades(level), new TradeSet(HolderSet.direct(trades), ContextIntProviders.exactly(2), false,
				Optional.of(Engineer.trades(level).identifier().withPrefix("trade_set/"))));
		}
	}
}

package dev.hemicraft.datagen;

import dev.hemicraft.energy.EnergyContent;
import dev.hemicraft.energy.cable.CableType;
import dev.hemicraft.materials.Materials;
import dev.hemicraft.processing.ProcessingContent;
import dev.hemicraft.worldgen.RuinKind;
import dev.hemicraft.worldgen.VanillaLoot;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.SimpleFabricLootTableSubProvider;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.EmptyLootItem;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;

/** Chests of the ruins (ADR-0042) and the industrial finds added to vanilla chests. */
public final class HCChestLootProvider extends SimpleFabricLootTableSubProvider {
	public HCChestLootProvider(FabricPackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
		super(output, registries, LootContextParamSets.CHEST);
	}

	@Override
	public void generate(BiConsumer<ResourceKey<LootTable>, LootTable.Builder> output) {
		output.accept(RuinKind.FACTORY.loot(), LootTable.lootTable()
			.withPool(rolls(3, 6)
				.add(item(Materials.REFINED_IRON.ingot, 12, 1, 4)).add(item(Materials.COPPER.plate, 12, 2, 6)).add(item(Materials.TIN.plate, 12, 2, 6))
				.add(item(Materials.IRON.gear, 8, 1, 3)).add(item(Materials.RUBBER, 10, 2, 6)).add(item(Items.REDSTONE, 8, 2, 6))
				.add(item(EnergyContent.CABLES.get(CableType.INSULATED_COPPER), 10, 2, 8)))
			.withPool(rolls(1, 2)
				.add(item(ProcessingContent.ELECTRONIC_CIRCUIT, 10, 1, 2)).add(item(ProcessingContent.MACHINE_CASING, 6, 1, 1))
				.add(item(EnergyContent.RE_BATTERY, 6, 1, 1)).add(item(ProcessingContent.SCRAP, 12, 2, 8))));
		output.accept(RuinKind.OIL_RIG.loot(), LootTable.lootTable()
			.withPool(rolls(3, 5)
				.add(item(Items.COAL, 12, 3, 9)).add(item(Materials.REFINED_IRON.ingot, 10, 1, 4)).add(item(Materials.BRONZE.ingot, 10, 1, 4))
				.add(item(Materials.IRON.gear, 10, 1, 3)).add(item(Items.BUCKET, 6, 1, 1)).add(item(Materials.TIN.plate, 8, 2, 5)))
			.withPool(rolls(1, 1)
				.add(item(dev.hemicraft.logistics.oil.OilContent.FUEL.bucket(), 5, 1, 1))
				.add(item(ProcessingContent.ELECTRONIC_CIRCUIT, 6, 1, 2)).add(EmptyLootItem.emptyItem().setWeight(4))));
		output.accept(RuinKind.WIND_STATION.loot(), LootTable.lootTable()
			.withPool(rolls(3, 5)
				.add(item(Items.COPPER_INGOT, 12, 2, 6)).add(item(Materials.TIN.ingot, 10, 1, 4))
				.add(item(EnergyContent.CABLES.get(CableType.COPPER), 12, 3, 9)).add(item(Items.BREAD, 8, 1, 3)).add(item(Items.STRING, 8, 1, 4)))
			.withPool(rolls(1, 1)
				.add(item(EnergyContent.RE_BATTERY, 8, 1, 2)).add(item(EnergyContent.WIND_MILL.block(), 3, 1, 1))
				.add(EmptyLootItem.emptyItem().setWeight(5))));
		output.accept(RuinKind.BUNKER.loot(), LootTable.lootTable()
			.withPool(rolls(4, 7)
				.add(item(Materials.REFINED_IRON.ingot, 10, 2, 6)).add(item(Materials.LEAD.ingot, 12, 2, 6)).add(item(Materials.URANIUM.raw, 6, 1, 3))
				.add(item(Materials.GOLD.plate, 8, 1, 4)).add(item(Items.DIAMOND, 3, 1, 2)).add(item(Materials.SILICON, 8, 2, 5))
				.add(item(Items.GOLDEN_APPLE, 2, 1, 1)))
			.withPool(rolls(1, 2)
				.add(item(ProcessingContent.ADVANCED_CIRCUIT, 8, 1, 2)).add(item(ProcessingContent.ADVANCED_ALLOY, 8, 1, 3))
				.add(item(EnergyContent.ENERGY_CRYSTAL, 3, 1, 1)).add(item(ProcessingContent.CARBON_PLATE, 5, 1, 2))));
		output.accept(RuinKind.LOST_TOWN.loot(), LootTable.lootTable()
			.withPool(rolls(2, 4)
				.add(item(Items.BREAD, 10, 1, 4)).add(item(Items.COAL, 12, 2, 6)).add(item(Items.COPPER_INGOT, 10, 1, 4))
				.add(item(Materials.TIN.ingot, 10, 1, 3)).add(item(Materials.RUBBER, 8, 1, 4)).add(item(Items.PAPER, 6, 1, 4))
				.add(item(ProcessingContent.SCRAP, 10, 1, 5)).add(item(Materials.IRON.gear, 5, 1, 1))
				.add(item(EnergyContent.CABLES.get(CableType.COPPER), 8, 2, 6)))
			.withPool(rolls(1, 1)
				.add(item(ProcessingContent.ELECTRONIC_CIRCUIT, 3, 1, 1)).add(item(EnergyContent.RE_BATTERY, 2, 1, 1))
				.add(EmptyLootItem.emptyItem().setWeight(8))));
		output.accept(VanillaLoot.WORKSHOP, LootTable.lootTable().withPool(rolls(3, 6)
			.add(item(Items.BREAD, 12, 1, 3)).add(item(Items.COPPER_INGOT, 12, 1, 5)).add(item(Materials.TIN.ingot, 10, 1, 4))
			.add(item(Materials.RUBBER, 10, 1, 5)).add(item(Items.REDSTONE, 8, 1, 4)).add(item(Materials.IRON.gear, 6, 1, 2))
			.add(item(Items.EMERALD, 5, 1, 2)).add(item(EnergyContent.CABLES.get(CableType.COPPER), 8, 2, 6))
			.add(item(Materials.TREETAP, 4, 1, 1)).add(item(ProcessingContent.ELECTRONIC_CIRCUIT, 2, 1, 1))));
		output.accept(VanillaLoot.FINDS, LootTable.lootTable().withPool(rolls(1, 2)
			.add(item(Materials.COPPER.plate, 10, 1, 4)).add(item(Materials.TIN.ingot, 10, 1, 3)).add(item(Materials.RUBBER, 8, 1, 3))
			.add(item(EnergyContent.CABLES.get(CableType.COPPER), 8, 2, 5)).add(item(Materials.IRON.gear, 5, 1, 1))
			.add(item(ProcessingContent.ELECTRONIC_CIRCUIT, 2, 1, 1)).add(EmptyLootItem.emptyItem().setWeight(20))));
	}

	private static LootPool.Builder rolls(int min, int max) {
		return LootPool.lootPool().setRolls(ContextIntProviders.between(min, max));
	}

	private static LootItem.Builder<?> item(ItemLike item, int weight, int min, int max) {
		return LootItem.lootTableItem(item).setWeight(weight).apply(SetItemCountFunction.setCount(ContextIntProviders.between(min, max)));
	}
}

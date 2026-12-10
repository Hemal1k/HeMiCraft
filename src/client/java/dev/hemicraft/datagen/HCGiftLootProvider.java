package dev.hemicraft.datagen;

import dev.hemicraft.materials.Materials;
import dev.hemicraft.processing.ScrapBoxItem;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.SimpleFabricLootTableSubProvider;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;

/** Gift loot tables: the scrap box (mostly junk, sometimes something useful, as in IC2). */
public final class HCGiftLootProvider extends SimpleFabricLootTableSubProvider {
	public HCGiftLootProvider(FabricPackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
		super(output, registries, LootContextParamSets.GIFT);
	}

	@Override
	public void generate(BiConsumer<ResourceKey<LootTable>, LootTable.Builder> output) {
		LootPool.Builder pool = LootPool.lootPool().setRolls(ContextIntProviders.exactly(1));
		entry(pool, Items.DIRT, 50);
		entry(pool, Items.STICK, 40);
		entry(pool, Items.GRAVEL, 30);
		entry(pool, Items.SHORT_GRASS, 30);
		entry(pool, Items.NETHERRACK, 20);
		entry(pool, Items.ROTTEN_FLESH, 20);
		entry(pool, Items.SOUL_SAND, 10);
		entry(pool, Items.APPLE, 15);
		entry(pool, Items.BREAD, 15);
		entry(pool, Items.WOODEN_SHOVEL, 10);
		entry(pool, Items.WOODEN_PICKAXE, 10);
		entry(pool, Items.LEATHER, 8);
		entry(pool, Items.FEATHER, 8);
		entry(pool, Items.BONE, 8);
		entry(pool, Items.CAKE, 4);
		entry(pool, Items.SLIME_BALL, 4);
		entry(pool, Materials.RUBBER, 10);
		entry(pool, Materials.COAL_DUST, 8);
		entry(pool, Materials.COPPER.dust, 6);
		entry(pool, Materials.TIN.dust, 6);
		entry(pool, Materials.IRON.dust, 5);
		entry(pool, Materials.GOLD.dust, 2);
		entry(pool, Materials.RESIN, 4);
		entry(pool, Items.REDSTONE, 4);
		entry(pool, Items.GLOWSTONE_DUST, 3);
		entry(pool, Materials.SILICON, 2);
		entry(pool, Items.DIAMOND, 1);
		output.accept(ScrapBoxItem.LOOT_TABLE, LootTable.lootTable().withPool(pool));
	}

	private static void entry(LootPool.Builder pool, Item item, int weight) {
		if (weight > 0) {
			pool.add(LootItem.lootTableItem(item).setWeight(weight));
		}
	}
}

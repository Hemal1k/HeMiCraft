package dev.hemicraft.datagen;

import net.fabricmc.fabric.api.datagen.v1.DataGeneratorEntrypoint;
import net.fabricmc.fabric.api.datagen.v1.FabricDataGenerator;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricDynamicRegistryProvider;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.core.registries.Registries;

import java.util.concurrent.CompletableFuture;

/** Data generation entrypoint (recipes, tags, models, loot tables, lang, worldgen, textures). Run with {@code gradlew runDatagen}. */
public final class HeMiCraftDataGenerator implements DataGeneratorEntrypoint {
	@Override
	public void onInitializeDataGenerator(FabricDataGenerator generator) {
		FabricDataGenerator.Pack pack = generator.createPack();
		pack.addProvider(HCModelProvider::new);
		pack.addProvider(HCTextureProvider::new);
		pack.addProvider(HCLanguageProvider::new);
		pack.addProvider(HCBlockLootProvider::new);
		pack.addProvider(HCGiftLootProvider::new);
		pack.addProvider(HCChestLootProvider::new);
		pack.addProvider((FabricPackOutput output) -> new dev.hemicraft.datagen.ruins.RuinTemplateProvider(output));
		pack.addProvider(HCRecipeProvider::new);
		pack.addProvider(HCAdvancements::new);
		HCTagProviders.BlockTagProvider blockTags = pack.addProvider(HCTagProviders.BlockTagProvider::new);
		pack.addProvider((output, registries) -> new HCTagProviders.ItemTagProvider(output, registries, blockTags));
		pack.addProvider(HCTagProviders.BiomeTagProvider::new);
		pack.addProvider(HCTagProviders.PoiTagProvider::new);
		pack.addProvider(WorldgenProvider::new);
	}

	@Override
	public void buildRegistry(RegistrySetBuilder registryBuilder) {
		registryBuilder.add(Registries.VILLAGER_TRADE, HCTrades::trades);
		registryBuilder.add(Registries.TRADE_SET, HCTrades::sets);
		registryBuilder.add(Registries.FEATURE, HCWorldgenBootstrap::features);
		registryBuilder.add(Registries.PLACED_FEATURE, HCWorldgenBootstrap::placedFeatures);
		registryBuilder.add(Registries.BIOME, HCWorldgenBootstrap::biomes);
		registryBuilder.add(Registries.TEMPLATE_POOL, HCWorldgenBootstrap::pools);
		registryBuilder.add(Registries.STRUCTURE, HCWorldgenBootstrap::structures);
		registryBuilder.add(Registries.STRUCTURE_SET, HCWorldgenBootstrap::structureSets);
	}

	private static final class WorldgenProvider extends FabricDynamicRegistryProvider {
		WorldgenProvider(FabricPackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
			super(output, registries);
		}

		@Override
		protected void configure(HolderLookup.Provider registries, Entries entries) {
			entries.addAll(registries.lookupOrThrow(Registries.VILLAGER_TRADE));
			entries.addAll(registries.lookupOrThrow(Registries.TRADE_SET));
			entries.addAll(registries.lookupOrThrow(Registries.FEATURE));
			entries.addAll(registries.lookupOrThrow(Registries.PLACED_FEATURE));
			entries.addAll(registries.lookupOrThrow(Registries.BIOME));
			entries.addAll(registries.lookupOrThrow(Registries.TEMPLATE_POOL));
			entries.addAll(registries.lookupOrThrow(Registries.STRUCTURE));
			entries.addAll(registries.lookupOrThrow(Registries.STRUCTURE_SET));
		}

		@Override
		public String getName() {
			return "HeMiCraft worldgen";
		}
	}
}

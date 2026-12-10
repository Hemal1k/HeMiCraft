package dev.hemicraft.worldgen;

import dev.hemicraft.core.config.CommonConfig;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

/** Attaches the generated placed features to biomes, honouring the worldgen toggles in {@link CommonConfig}. */
public final class HCBiomeModifications {
	private HCBiomeModifications() {
	}

	public static void init() {
		CommonConfig.Worldgen config = CommonConfig.get().worldgen;
		ore(config.tinOre, HCFeatures.PLACED_ORE_TIN);
		ore(config.silverOre, HCFeatures.PLACED_ORE_SILVER);
		ore(config.leadOre, HCFeatures.PLACED_ORE_LEAD);
		ore(config.uraniumOre, HCFeatures.PLACED_ORE_URANIUM);
		ore(config.electrotineOre, HCFeatures.PLACED_ORE_ELECTROTINE);
		ore(config.rubyOre, HCFeatures.PLACED_ORE_RUBY);
		ore(config.sapphireOre, HCFeatures.PLACED_ORE_SAPPHIRE);
		ore(config.peridotOre, HCFeatures.PLACED_ORE_PERIDOT);
		if (config.marble) {
			BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Decoration.UNDERGROUND_ORES, HCFeatures.PLACED_ORE_MARBLE);
		}
		if (config.rubberTrees) {
			BiomeModifications.addFeature(BiomeSelectors.tag(HCFeatures.HAS_RUBBER_TREE_COMMON), GenerationStep.Decoration.VEGETAL_DECORATION,
				HCFeatures.PLACED_RUBBER_TREE_COMMON);
			BiomeModifications.addFeature(BiomeSelectors.tag(HCFeatures.HAS_RUBBER_TREE_RARE), GenerationStep.Decoration.VEGETAL_DECORATION,
				HCFeatures.PLACED_RUBBER_TREE_RARE);
		}
		if (config.marbleCaves) {
			BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Decoration.UNDERGROUND_STRUCTURES,
				HCFeatures.PLACED_MARBLE_CAVE);
		}
		// no biome filter: the feature itself follows the border of the biome column by column
		BiomeModifications.addFeature(BiomeSelectors.includeByKey(HCFeatures.OIL_BARRENS), GenerationStep.Decoration.RAW_GENERATION,
			HCFeatures.PLACED_BARRENS_GROUND);
		if (config.oilWells) {
			BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Decoration.LAKES, HCFeatures.PLACED_OIL_WELL);
		}
	}

	private static void ore(boolean enabled, ResourceKey<PlacedFeature> feature) {
		if (enabled) {
			BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Decoration.UNDERGROUND_ORES, feature);
		}
	}
}

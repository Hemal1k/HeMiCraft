package dev.hemicraft.datagen;

import net.minecraft.world.level.levelgen.feature.trunkplacers.ForkingTrunkPlacer;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.data.worldgen.Pools;
import java.util.function.Function;
import dev.hemicraft.HeMiCraft;
import dev.hemicraft.datagen.ruins.RuinPieces;
import dev.hemicraft.worldgen.AvoidingPlacement;
import dev.hemicraft.worldgen.RuinKind;
import dev.hemicraft.worldgen.RuinStructure;
import com.mojang.datafixers.util.Pair;
import dev.hemicraft.worldgen.VolcanoKind;
import net.minecraft.core.Vec3i;
import java.util.Optional;
import java.util.ArrayList;
import dev.hemicraft.materials.Materials;
import dev.hemicraft.materials.Resin;
import dev.hemicraft.materials.RubberLogBlock;
import dev.hemicraft.worldgen.BarrensFeature;
import dev.hemicraft.worldgen.OilWellFeature;
import net.minecraft.data.worldgen.BiomeDefaultFeatures;
import net.minecraft.data.worldgen.biome.OverworldBiomes;
import net.minecraft.util.ARGB;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSpecialEffects;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.levelgen.GenerationStep;
import dev.hemicraft.worldgen.HCFeatures;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BlockStateProviders;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.data.worldgen.placement.PlacementUtils;
import net.minecraft.data.worldgen.placement.VegetationPlacements;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.random.WeightedList;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.feature.BlockReplacement;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.OreFeature;
import net.minecraft.world.level.levelgen.feature.TreeFeature;
import net.minecraft.world.level.levelgen.feature.featuresize.TwoLayersFeatureSize;
import net.minecraft.world.level.levelgen.feature.foliageplacers.RandomSpreadFoliagePlacer;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.feature.stateproviders.WeightedStateProvider;
import net.minecraft.world.level.levelgen.structure.BuiltinStructureSets;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.AbstractSpreadingStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import dev.hemicraft.worldgen.VolcanoStructure;
import net.minecraft.world.level.levelgen.placement.BiomeFilter;
import net.minecraft.world.level.levelgen.placement.CountPlacement;
import net.minecraft.world.level.levelgen.placement.HeightRangePlacement;
import net.minecraft.world.level.levelgen.placement.InSquarePlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.RarityFilter;
import net.minecraft.world.level.levelgen.structure.templatesystem.HeightMatchTest;
import net.minecraft.world.level.levelgen.structure.templatesystem.RuleTest;
import net.minecraft.world.level.levelgen.structure.templatesystem.TagMatchTest;

import java.util.List;

/** Worldgen features and placements (numbers from docs/design/worldgen.md). Written to JSON by datagen. */
final class HCWorldgenBootstrap {
	private HCWorldgenBootstrap() {
	}

	/** {@code test} and {@code then} where {@code test} matches, otherwise {@code otherwise}. */
	private static RuleTest either(RuleTest test, RuleTest then, RuleTest otherwise) {
		return RuleTest.anyOf(RuleTest.allOf(test, then), RuleTest.allOf(RuleTest.not(test), otherwise));
	}

	static void features(BootstrapContext<Feature> context) {
		RuleTest stone = either(new TagMatchTest(BlockTags.HEIGHT_SPECIFIC_ORE_REPLACEABLES), HeightMatchTest.min(0),
			new TagMatchTest(BlockTags.STONE_ORE_REPLACEABLES));
		RuleTest deepslate = either(new TagMatchTest(BlockTags.HEIGHT_SPECIFIC_ORE_REPLACEABLES), HeightMatchTest.max(8),
			new TagMatchTest(BlockTags.DEEPSLATE_ORE_REPLACEABLES));
		RuleTest naturalStone = new TagMatchTest(BlockTags.BASE_STONE_OVERWORLD);

		ore(context, HCFeatures.ORE_TIN, stone, deepslate, Materials.TIN.ore, Materials.TIN.deepslateOre, 8);
		ore(context, HCFeatures.ORE_SILVER, stone, deepslate, Materials.SILVER.ore, Materials.SILVER.deepslateOre, 9);
		ore(context, HCFeatures.ORE_LEAD, stone, deepslate, Materials.LEAD.ore, Materials.LEAD.deepslateOre, 8);
		ore(context, HCFeatures.ORE_URANIUM, stone, deepslate, Materials.URANIUM.ore, Materials.URANIUM.deepslateOre, 4);
		ore(context, HCFeatures.ORE_ELECTROTINE, stone, deepslate, Materials.ELECTROTINE_ORE, Materials.DEEPSLATE_ELECTROTINE_ORE, 8);
		ore(context, HCFeatures.ORE_RUBY, stone, deepslate, Materials.RUBY.ore, Materials.RUBY.deepslateOre, 8);
		ore(context, HCFeatures.ORE_SAPPHIRE, stone, deepslate, Materials.SAPPHIRE.ore, Materials.SAPPHIRE.deepslateOre, 8);
		ore(context, HCFeatures.ORE_PERIDOT, stone, deepslate, Materials.PERIDOT.ore, Materials.PERIDOT.deepslateOre, 10);
		context.register(HCFeatures.ORE_MARBLE, new OreFeature(naturalStone, Materials.MARBLE.defaultBlockState(), 60));

		HolderGetter<BlockStateProvider> providers = context.lookup(Registries.BLOCK_STATE_PROVIDER);
		context.register(HCFeatures.OIL_WELL, new OilWellFeature());
		context.register(HCFeatures.BARRENS_GROUND, new BarrensFeature(BarrensFeature.Part.GROUND));
		context.register(HCFeatures.OIL_SEEP, new BarrensFeature(BarrensFeature.Part.SEEP));
		context.register(HCFeatures.DEAD_TREE, new BarrensFeature(BarrensFeature.Part.DEAD_TREE));
		context.register(HCFeatures.MARBLE_CAVE, new dev.hemicraft.worldgen.MarbleCaveFeature());
		context.register(HCFeatures.RUBBER_TREE, new TreeFeature.Builder(
				new WeightedStateProvider(rubberLogs()),
				// like the Para rubber tree: a tall, straight trunk to tap that forks high up into an open, uneven crown
				new ForkingTrunkPlacer(8, 3, 2),
				BlockStateProvider.of(Materials.RUBBER_LEAVES),
				new RandomSpreadFoliagePlacer(ConstantInt.of(3), ConstantInt.of(0), ConstantInt.of(3), 90),
				new TwoLayersFeatureSize(1, 0, 2),
				providers.getOrThrow(BlockStateProviders.SOIL_BENEATH_TREE))
			.ignoreVines()
			.build());
	}

	/** 75 % plain log, 25 % log with a wet resin spot facing a random horizontal direction. */
	private static WeightedList.Builder<BlockState> rubberLogs() {
		WeightedList.Builder<BlockState> builder = WeightedList.<BlockState>builder().add(Materials.RUBBER_LOG.defaultBlockState(), 12);
		for (Direction direction : Direction.Plane.HORIZONTAL) {
			builder.add(Materials.RUBBER_LOG.defaultBlockState().setValue(RubberLogBlock.RESIN, Resin.WET).setValue(RubberLogBlock.FACING, direction), 1);
		}
		return builder;
	}

	private static void ore(BootstrapContext<Feature> context, ResourceKey<Feature> key, RuleTest stone, RuleTest deepslate, Block ore,
			Block deepslateOre, int size) {
		context.register(key, new OreFeature(List.of(BlockReplacement.replace(stone, ore.defaultBlockState()),
			BlockReplacement.replace(deepslate, deepslateOre.defaultBlockState())), size));
	}

	static void structures(BootstrapContext<Structure> context) {
		for (VolcanoKind kind : VolcanoKind.values()) {
			context.register(HCFeatures.volcano(kind), new VolcanoStructure(new Structure.StructureSettings.Builder(
				context.lookup(Registries.BIOME).getOrThrow(HCFeatures.HAS_VOLCANO))
				.generationStep(GenerationStep.Decoration.RAW_GENERATION).build(), kind));
		}
		for (RuinKind kind : RuinKind.values()) {
			context.register(kind.structure(), new RuinStructure(new Structure.StructureSettings.Builder(
				context.lookup(Registries.BIOME).getOrThrow(kind.biomes()))
				.terrainAdapation(kind == RuinKind.BUNKER ? TerrainAdjustment.NONE : TerrainAdjustment.BEARD_THIN).build(), kind,
				context.lookup(Registries.TEMPLATE_POOL).getOrThrow(kind.pool())));
		}
	}

	static void pools(BootstrapContext<StructureTemplatePool> context) {
		Holder<StructureTemplatePool> empty = context.lookup(Registries.TEMPLATE_POOL).getOrThrow(Pools.EMPTY);
		for (RuinKind kind : RuinKind.values()) {
			List<Pair<Function<StructureTemplatePool.Projection, ? extends StructurePoolElement>, Integer>> variants = new ArrayList<>();
			for (int i = 0; i < RuinKind.VARIANTS; i++) {
				variants.add(Pair.of(StructurePoolElement.single(kind.template(i).toString()), 1));
			}
			context.register(kind.pool(), new StructureTemplatePool(empty, variants, StructureTemplatePool.Projection.RIGID));
		}
		RuinPieces.pools().forEach((pool, pieces) -> {
			List<Pair<Function<StructureTemplatePool.Projection, ? extends StructurePoolElement>, Integer>> elements = new ArrayList<>();
			for (RuinPieces.Piece piece : pieces) {
				for (int i = 0; i < RuinPieces.VARIANTS; i++) {
					elements.add(Pair.of(StructurePoolElement.single(piece.template(i).toString()), piece.weight()));
				}
			}
			String fallback = RuinPieces.fallback(pool);
			context.register(poolKey(pool), new StructureTemplatePool(
				fallback == null ? empty : context.lookup(Registries.TEMPLATE_POOL).getOrThrow(poolKey(fallback)), elements,
				pool.startsWith(RuinPieces.STREET) ? StructureTemplatePool.Projection.TERRAIN_MATCHING : StructureTemplatePool.Projection.RIGID));
		});
	}

	private static ResourceKey<StructureTemplatePool> poolKey(String name) {
		return ResourceKey.create(Registries.TEMPLATE_POOL, HeMiCraft.id("ruins/" + name));
	}

	/** One try in 64 × 64 chunks, well away from villages; the giant with the lava streams is the most common kind. */
	@SuppressWarnings("deprecation")
	static void structureSets(BootstrapContext<StructureSet> context) {
		HolderGetter<Structure> structures = context.lookup(Registries.STRUCTURE);
		List<StructureSet.StructureSelectionEntry> kinds = new ArrayList<>();
		for (VolcanoKind kind : VolcanoKind.values()) {
			kinds.add(StructureSet.entry(structures.getOrThrow(HCFeatures.volcano(kind)), kind == VolcanoKind.STRATOVOLCANO ? 3 : 2));
		}
		context.register(HCFeatures.VOLCANOES, new StructureSet(kinds, new RandomSpreadStructurePlacement(Vec3i.ZERO,
			AbstractSpreadingStructurePlacement.FrequencyReductionMethod.DEFAULT, 1.0F, 1573928461,
			Optional.of(new AbstractSpreadingStructurePlacement.ExclusionZone(
				context.lookup(Registries.STRUCTURE_SET).getOrThrow(BuiltinStructureSets.VILLAGES), 12)),
			38, 16, RandomSpreadType.LINEAR)));
		List<StructureSet.StructureSelectionEntry> ruins = new ArrayList<>();
		for (RuinKind kind : RuinKind.values()) {
			if (kind != RuinKind.LOST_TOWN) {
				ruins.add(StructureSet.entry(structures.getOrThrow(kind.structure()), kind.weight));
			}
		}
		context.register(HCFeatures.RUINS, new StructureSet(ruins, new AvoidingPlacement(22, 9, 918273645, List.of(
			avoid(context, HCFeatures.VOLCANOES, 12), avoid(context, HCFeatures.LOST_TOWNS, 12), avoid(context, BuiltinStructureSets.VILLAGES, 7)))));
		context.register(HCFeatures.LOST_TOWNS, new StructureSet(
			List.of(StructureSet.entry(structures.getOrThrow(RuinKind.LOST_TOWN.structure()), 1)), new AvoidingPlacement(36, 18, 246813579, List.of(
			avoid(context, HCFeatures.VOLCANOES, 16), avoid(context, BuiltinStructureSets.VILLAGES, 12)))));
	}

	@SuppressWarnings("deprecation")
	private static AbstractSpreadingStructurePlacement.ExclusionZone avoid(BootstrapContext<StructureSet> context, ResourceKey<StructureSet> set, int chunks) {
		return new AbstractSpreadingStructurePlacement.ExclusionZone(context.lookup(Registries.STRUCTURE_SET).getOrThrow(set), chunks);
	}

	static void biomes(BootstrapContext<Biome> context) {
		BiomeGenerationSettings.Builder generation = new BiomeGenerationSettings.Builder(context.lookup(Registries.PLACED_FEATURE),
			context.lookup(Registries.CARVER));
		OverworldBiomes.globalOverworldGeneration(generation);
		generation.addFeature(GenerationStep.Decoration.LAKES, HCFeatures.PLACED_OIL_WELL_BARRENS);
		generation.addFeature(GenerationStep.Decoration.LAKES, HCFeatures.PLACED_OIL_SEEP);
		BiomeDefaultFeatures.addDefaultOres(generation);
		BiomeDefaultFeatures.addDefaultSoftDisks(generation);
		BiomeDefaultFeatures.addBadlandGrass(generation);
		BiomeDefaultFeatures.addDefaultMushrooms(generation);
		generation.addFeature(GenerationStep.Decoration.VEGETAL_DECORATION, HCFeatures.PLACED_DEAD_TREE);
		MobSpawnSettings.Builder mobs = new MobSpawnSettings.Builder();
		mobs.addSpawn(EntityTypes.ARMADILLO, 6, 1, 2);
		BiomeDefaultFeatures.commonSpawns(mobs);
		context.register(HCFeatures.OIL_BARRENS, new Biome.BiomeBuilder().hasPrecipitation(false).temperature(1.6F).downfall(0.0F)
			.setAttribute(EnvironmentAttributes.SKY_COLOR, ARGB.vector3fFromRGB24(0x9FA8A0))
			.setAttribute(EnvironmentAttributes.FOG_COLOR, ARGB.vector3fFromRGB24(0xB9B39A))
			.setAttribute(EnvironmentAttributes.SNOW_GOLEM_MELTS, true)
			.specialEffects(new BiomeSpecialEffects.Builder().waterColor(0x53685C).grassColorOverride(0x8F8554).foliageColorOverride(0x8A7F48).build())
			.mobSpawnSettings(mobs.build()).generationSettings(generation.build()).build());
	}

	static void placedFeatures(BootstrapContext<PlacedFeature> context) {
		HolderGetter<Feature> features = context.lookup(Registries.FEATURE);
		placeOre(context, features, HCFeatures.PLACED_ORE_TIN, HCFeatures.ORE_TIN, CountPlacement.of(8),
			HeightRangePlacement.triangle(VerticalAnchor.absolute(-24), VerticalAnchor.absolute(56)));
		placeOre(context, features, HCFeatures.PLACED_ORE_SILVER, HCFeatures.ORE_SILVER, CountPlacement.of(6),
			HeightRangePlacement.triangle(VerticalAnchor.absolute(-64), VerticalAnchor.absolute(32)));
		placeOre(context, features, HCFeatures.PLACED_ORE_LEAD, HCFeatures.ORE_LEAD, CountPlacement.of(4),
			HeightRangePlacement.triangle(VerticalAnchor.absolute(-64), VerticalAnchor.absolute(32)));
		placeOre(context, features, HCFeatures.PLACED_ORE_URANIUM, HCFeatures.ORE_URANIUM, CountPlacement.of(2),
			HeightRangePlacement.uniform(VerticalAnchor.absolute(-64), VerticalAnchor.absolute(16)));
		placeOre(context, features, HCFeatures.PLACED_ORE_ELECTROTINE, HCFeatures.ORE_ELECTROTINE, CountPlacement.of(4),
			HeightRangePlacement.uniform(VerticalAnchor.absolute(-32), VerticalAnchor.absolute(32)));
		placeOre(context, features, HCFeatures.PLACED_ORE_RUBY, HCFeatures.ORE_RUBY, CountPlacement.of(1),
			HeightRangePlacement.triangle(VerticalAnchor.absolute(-80), VerticalAnchor.absolute(80)));
		placeOre(context, features, HCFeatures.PLACED_ORE_SAPPHIRE, HCFeatures.ORE_SAPPHIRE, CountPlacement.of(1),
			HeightRangePlacement.triangle(VerticalAnchor.absolute(-80), VerticalAnchor.absolute(80)));
		placeOre(context, features, HCFeatures.PLACED_ORE_PERIDOT, HCFeatures.ORE_PERIDOT, CountPlacement.of(1),
			HeightRangePlacement.triangle(VerticalAnchor.absolute(-80), VerticalAnchor.absolute(80)));
		placeOre(context, features, HCFeatures.PLACED_ORE_MARBLE, HCFeatures.ORE_MARBLE, RarityFilter.onAverageOnceEvery(6),
			HeightRangePlacement.uniform(VerticalAnchor.absolute(0), VerticalAnchor.absolute(120)));

		Holder<Feature> tree = features.getOrThrow(HCFeatures.RUBBER_TREE);
		PlacementUtils.register(context, HCFeatures.PLACED_RUBBER_TREE_COMMON, tree,
			VegetationPlacements.treePlacement(RarityFilter.onAverageOnceEvery(2), Materials.RUBBER_SAPLING));
		PlacementUtils.register(context, HCFeatures.PLACED_RUBBER_TREE_RARE, tree,
			VegetationPlacements.treePlacement(RarityFilter.onAverageOnceEvery(8), Materials.RUBBER_SAPLING));

		PlacementUtils.register(context, HCFeatures.PLACED_OIL_WELL, features.getOrThrow(HCFeatures.OIL_WELL),
			RarityFilter.onAverageOnceEvery(300), InSquarePlacement.spread(), BiomeFilter.biome());
		PlacementUtils.register(context, HCFeatures.PLACED_OIL_WELL_BARRENS, features.getOrThrow(HCFeatures.OIL_WELL),
			RarityFilter.onAverageOnceEvery(40), InSquarePlacement.spread(), BiomeFilter.biome());
		PlacementUtils.register(context, HCFeatures.PLACED_BARRENS_GROUND, features.getOrThrow(HCFeatures.BARRENS_GROUND));
		PlacementUtils.register(context, HCFeatures.PLACED_OIL_SEEP, features.getOrThrow(HCFeatures.OIL_SEEP),
			RarityFilter.onAverageOnceEvery(3), InSquarePlacement.spread(), BiomeFilter.biome());
		PlacementUtils.register(context, HCFeatures.PLACED_DEAD_TREE, features.getOrThrow(HCFeatures.DEAD_TREE),
			RarityFilter.onAverageOnceEvery(2), InSquarePlacement.spread(), BiomeFilter.biome());
		PlacementUtils.register(context, HCFeatures.PLACED_MARBLE_CAVE, features.getOrThrow(HCFeatures.MARBLE_CAVE),
			RarityFilter.onAverageOnceEvery(16), InSquarePlacement.spread(),
			HeightRangePlacement.uniform(VerticalAnchor.absolute(8), VerticalAnchor.absolute(48)), BiomeFilter.biome());
	}

	private static void placeOre(BootstrapContext<PlacedFeature> context, HolderGetter<Feature> features, ResourceKey<PlacedFeature> key,
			ResourceKey<Feature> feature, PlacementModifier frequency, PlacementModifier height) {
		PlacementUtils.register(context, key, features.getOrThrow(feature), frequency, InSquarePlacement.spread(), height, BiomeFilter.biome());
	}
}

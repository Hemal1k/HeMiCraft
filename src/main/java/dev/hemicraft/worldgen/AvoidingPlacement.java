package dev.hemicraft.worldgen;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.hemicraft.core.config.CommonConfig;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Vec3i;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;

/** A random spread that keeps its distance from any number of other structure sets; vanilla allows only one. */
public final class AvoidingPlacement extends RandomSpreadStructurePlacement {
	public static final MapCodec<RandomSpreadStructurePlacement> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
		ExtraCodecs.POSITIVE_INT.fieldOf("spacing").forGetter(RandomSpreadStructurePlacement::spacing),
		ExtraCodecs.NON_NEGATIVE_INT.fieldOf("separation").forGetter(RandomSpreadStructurePlacement::separation),
		ExtraCodecs.NON_NEGATIVE_INT.fieldOf("salt").forGetter(p -> ((AvoidingPlacement) p).salt()),
		ExclusionZone.CODEC.listOf().fieldOf("avoid").forGetter(p -> ((AvoidingPlacement) p).avoid)
	).apply(i, AvoidingPlacement::new));

	@SuppressWarnings("deprecation")
	private final List<ExclusionZone> avoid;

	@SuppressWarnings("deprecation")
	public AvoidingPlacement(int spacing, int separation, int salt, List<ExclusionZone> avoid) {
		super(Vec3i.ZERO, FrequencyReductionMethod.DEFAULT, 1.0F, salt, Optional.empty(), spacing, separation, RandomSpreadType.LINEAR);
		this.avoid = avoid;
	}

	@Override
	@SuppressWarnings("deprecation")
	public boolean applyInteractionsWithOtherStructures(ChunkGeneratorStructureState state, int x, int z) {
		return CommonConfig.get().worldgen.ruins && avoid.stream().noneMatch(zone -> state.hasStructureChunkInRange(zone.otherSet(), x, z, zone.chunkCount()));
	}

	@Override
	public MapCodec<RandomSpreadStructurePlacement> codec() {
		return CODEC;
	}
}

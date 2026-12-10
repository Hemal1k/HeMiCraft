package dev.hemicraft.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.pools.alias.PoolAliasLookup;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;

/** A ruin (ADR-0042): assembled like a village, but only where the ground is level and dry enough for its size. */
public final class RuinStructure extends Structure {
	private static final Codec<RuinKind> KIND = StringRepresentable.fromEnum(RuinKind::values);
	public static final MapCodec<RuinStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
		settingsCodec(i),
		KIND.fieldOf("kind").forGetter(s -> s.kind),
		StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(s -> s.start)
	).apply(i, RuinStructure::new));

	private final RuinKind kind;
	private final Holder<StructureTemplatePool> start;

	public RuinStructure(StructureSettings settings, RuinKind kind, Holder<StructureTemplatePool> start) {
		super(settings);
		this.kind = kind;
		this.start = start;
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		if (!suitable(context)) {
			return Optional.empty();
		}
		return JigsawPlacement.addPieces(context, start, Optional.empty(), kind.depth,
			new BlockPos(context.chunkPos().getMinBlockX(), kind.bottom, context.chunkPos().getMinBlockZ()), false,
			Optional.of(Heightmap.Types.WORLD_SURFACE_WG), new JigsawStructure.MaxDistance(kind.reach), PoolAliasLookup.EMPTY,
			JigsawStructure.DEFAULT_DIMENSION_PADDING, JigsawStructure.DEFAULT_LIQUID_SETTINGS);
	}

	private boolean suitable(GenerationContext context) {
		int lowest = Integer.MAX_VALUE;
		int highest = Integer.MIN_VALUE;
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				int height = context.chunkGenerator().getFirstFreeHeight(context.chunkPos().getMiddleBlockX() + dx * kind.site,
					context.chunkPos().getMiddleBlockZ() + dz * kind.site, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
				lowest = Math.min(lowest, height);
				highest = Math.max(highest, height);
				if (highest - lowest > kind.relief || lowest < context.chunkGenerator().getSeaLevel() - kind.shallows) {
					return false;
				}
			}
		}
		return true;
	}

	@Override
	public StructureType<?> type() {
		return HCFeatures.RUIN_TYPE;
	}
}

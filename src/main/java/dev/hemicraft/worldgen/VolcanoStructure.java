package dev.hemicraft.worldgen;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.hemicraft.core.config.CommonConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/**
 * A volcano bigger than most mountains (ADR-0036). A structure, because features may only touch the chunks next to
 * theirs; it can therefore also be found with {@code /locate}. Only on land, and nowhere when
 * {@code worldgen.volcanoes} is off.
 */
public final class VolcanoStructure extends Structure {
	public static final MapCodec<VolcanoStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
		settingsCodec(i), VolcanoKind.CODEC.fieldOf("kind").forGetter(s -> s.kind)).apply(i, VolcanoStructure::new));
	/** Space kept between the summit and the build limit. */
	private static final int HEADROOM = 16;

	private final VolcanoKind kind;

	public VolcanoStructure(StructureSettings settings, VolcanoKind kind) {
		super(settings);
		this.kind = kind;
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		if (!CommonConfig.get().worldgen.volcanoes) {
			return Optional.empty();
		}
		WorldgenRandom random = context.random();
		int x = context.chunkPos().getMiddleBlockX();
		int z = context.chunkPos().getMiddleBlockZ();
		int radius = random.nextIntBetweenInclusive(kind.minRadius, kind.maxRadius);
		int base = surface(context, x, z);
		if (base <= context.chunkGenerator().getSeaLevel()) {
			return Optional.empty();
		}
		int lowest = base;
		for (int i = 0; i < 8; i++) {
			double angle = Math.PI * i / 4;
			int y = surface(context, x + (int) (Math.cos(angle) * radius * 0.8), z + (int) (Math.sin(angle) * radius * 0.8));
			if (y <= context.chunkGenerator().getSeaLevel()) {
				return Optional.empty();
			}
			lowest = Math.min(lowest, y);
		}
		int baseY = (base + lowest) / 2;
		int room = context.heightAccessor().getMaxY() - HEADROOM - baseY;
		int height = Math.min(room, random.nextIntBetweenInclusive(kind.minHeight, kind.maxHeight));
		if (height < kind.minHeight) {
			return Optional.empty();
		}
		VolcanoShape shape = new VolcanoShape(kind, random.nextLong(), radius, height, baseY);
		return Optional.of(new GenerationStub(new BlockPos(x, base, z), builder -> builder.addPiece(new VolcanoPiece(x, z, shape))));
	}

	/** Y of the surface including water. */
	private static int surface(GenerationContext context, int x, int z) {
		return context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(),
			context.randomState());
	}

	@Override
	public StructureType<?> type() {
		return HCFeatures.VOLCANO_TYPE;
	}
}

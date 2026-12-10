package dev.hemicraft.processing.plant;

import dev.hemicraft.processing.ProcessingContent;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** The walls: machine casings at the edges; in the middle of each side a port, an advanced casing or glass. */
final class PlantHull {
	private PlantHull() {
	}

	/** What may stand at a place; the first block is named when it is missing. */
	enum Part {
		EDGE(state -> state.is(ProcessingContent.MACHINE_CASING)),
		FACE(state -> state.is(PlantContent.PORT) || state.is(ProcessingContent.ADVANCED_MACHINE_CASING) || state.is(ConventionalBlockTags.GLASS_BLOCKS));

		final Predicate<BlockState> fits;

		Part(Predicate<BlockState> fits) {
			this.fits = fits;
		}

		Block block() {
			return this == EDGE ? ProcessingContent.MACHINE_CASING : ProcessingContent.ADVANCED_MACHINE_CASING;
		}
	}

	/** The places in the middle of the sides, without the front. */
	static List<BlockPos> faces(BlockPos front, BlockPos middle) {
		return Stream.of(Direction.values()).map(middle::relative).filter(pos -> !pos.equals(front)).toList();
	}

	static Map<BlockPos, Part> missing(Level level, BlockPos front, BlockPos middle) {
		Map<BlockPos, Part> missing = new LinkedHashMap<>();
		for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-1, -1, -1), middle.offset(1, 1, 1))) {
			int distance = pos.distManhattan(middle);
			if (distance == 0 || pos.equals(front)) {
				continue;
			}
			Part part = distance == 1 ? Part.FACE : Part.EDGE;
			if (!level.isLoaded(pos) || !part.fits.test(level.getBlockState(pos))) {
				missing.put(pos.immutable(), part);
			}
		}
		return missing;
	}
}

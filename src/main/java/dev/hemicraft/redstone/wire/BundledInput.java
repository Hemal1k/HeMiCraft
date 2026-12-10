package dev.hemicraft.redstone.wire;

import dev.hemicraft.api.redstone.BundledApi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

/** Reads bundled emitters next to a bundled cable: on the sides it points at (not linked to wires) and below it. */
final class BundledInput {
	private BundledInput() {
	}

	static int[] read(Level level, BlockPos pos, Direction face, int linkedSides) {
		int[] input = new int[WirePart.CHANNELS];
		for (Direction side : Direction.values()) {
			if (side == face.getOpposite() || (linkedSides & 1 << side.ordinal()) != 0) {
				continue;
			}
			BundledApi.BundledEmitter emitter = BundledApi.EMITTER.find(level, pos.relative(side), side.getOpposite());
			if (emitter != null) {
				for (int c = 0; c < WirePart.CHANNELS; c++) {
					input[c] = Math.max(input[c], Math.clamp(emitter.bundledSignal(c), 0, WireNet.MAX));
				}
			}
		}
		return input;
	}
}

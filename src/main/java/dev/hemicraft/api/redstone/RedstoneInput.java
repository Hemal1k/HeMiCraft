package dev.hemicraft.api.redstone;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

/**
 * The one "is this block powered" check every machine uses (ADR-0016): a vanilla redstone signal, or any channel of a
 * bundled cable lying against the block.
 */
public final class RedstoneInput {
	private RedstoneInput() {
	}

	public static boolean powered(Level level, BlockPos pos) {
		int channels = bundledChannels(level, pos);
		if (level.getBlockEntity(pos) instanceof ControlChannel listener && listener.controlChannel() >= 0) {
			// a block set to one channel hears only that one; white is also a plain redstone signal
			int channel = listener.controlChannel();
			return (channels >> channel & 1) != 0 || channel == 0 && level.hasNeighborSignal(pos);
		}
		return level.hasNeighborSignal(pos) || channels != 0;
	}

	/** Bit mask of the bundled channels above 0 that arrive at any face of the block. */
	public static int bundledChannels(Level level, BlockPos pos) {
		int mask = 0;
		for (Direction side : Direction.values()) {
			BundledApi.BundledReader reader = BundledApi.READER.find(level, pos.relative(side), side.getOpposite());
			if (reader != null) {
				for (int c = 0; c < BundledApi.CHANNELS; c++) {
					if (reader.bundledSignal(c) > 0) {
						mask |= 1 << c;
					}
				}
			}
		}
		return mask;
	}
}

package dev.hemicraft.api.redstone;

import dev.hemicraft.HeMiCraft;
import net.fabricmc.fabric.api.lookup.v1.block.BlockApiLookup;
import net.minecraft.core.Direction;

/**
 * Bundled redstone (16 channels, strength 0..255 each) between bundled cables and other blocks. The direction is the
 * face of the queried block that touches the cable. Blocks that send register an {@link BundledEmitter}; blocks that
 * listen read the cable next to them with {@link BundledReader}.
 */
public final class BundledApi {
	public static final int CHANNELS = 16;

	public static final BlockApiLookup<BundledEmitter, Direction> EMITTER =
		BlockApiLookup.get(HeMiCraft.id("bundled_emitter"), BundledEmitter.class, Direction.class);
	public static final BlockApiLookup<BundledReader, Direction> READER =
		BlockApiLookup.get(HeMiCraft.id("bundled_reader"), BundledReader.class, Direction.class);

	private BundledApi() {
	}

	/** A block that sends a bundled signal out of one of its faces. */
	@FunctionalInterface
	public interface BundledEmitter {
		/** Strength 0..255 of channel {@code channel} (0 = white … 15 = black) sent out of the queried face. */
		int bundledSignal(int channel);
	}

	/** Bundled signal that arrives at a face of a block (offered by the cables lying next to it). */
	@FunctionalInterface
	public interface BundledReader {
		int bundledSignal(int channel);
	}
}

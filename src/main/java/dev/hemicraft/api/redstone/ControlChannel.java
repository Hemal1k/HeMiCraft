package dev.hemicraft.api.redstone;

/**
 * A block that listens to one bundled channel only (ADR-0066). {@link RedstoneInput#powered} then ignores the other
 * channels of bundled cables and cable control cores; a plain redstone signal still counts.
 */
public interface ControlChannel {
	/** 0 (white) to 15 (black), or -1 for every channel. */
	int controlChannel();
}

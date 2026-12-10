package dev.hemicraft.logistics.quarry;

import java.util.Locale;

/** What the filler does with each cell of its box (ADR-0026). */
public enum FillerPattern {
	/** Every cell gets a block. */
	FILL(false),
	/** Every block is removed, top down. */
	CLEAR(true),
	/** Hollow box: floor, walls and ceiling. */
	BOX(false),
	/** Only the twelve edges. */
	FRAME(false),
	/** Solid stepped pyramid, one block in from each side per layer. */
	PYRAMID(false),
	/** Clears everything above the bottom layer and fills holes in the bottom layer. */
	FLATTEN(true);

	public enum Action { NONE, PLACE, REMOVE }

	/** Whether the cursor walks the box from the top layer down. */
	public final boolean topDown;

	FillerPattern(boolean topDown) {
		this.topDown = topDown;
	}

	public String key() {
		return "gui.hemicraft.filler.pattern." + name().toLowerCase(Locale.ROOT);
	}

	public FillerPattern next() {
		FillerPattern[] all = values();
		return all[(ordinal() + 1) % all.length];
	}

	public static FillerPattern of(int ordinal) {
		FillerPattern[] all = values();
		return all[Math.clamp(ordinal, 0, all.length - 1)];
	}

	/** The action for cell (x, y, z) of the box [min, max] (inclusive on all axes). */
	public Action action(int x, int y, int z, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
		int bounds = (x == minX || x == maxX ? 1 : 0) + (y == minY || y == maxY ? 1 : 0) + (z == minZ || z == maxZ ? 1 : 0);
		return switch (this) {
			case FILL -> Action.PLACE;
			case CLEAR -> Action.REMOVE;
			case BOX -> bounds >= 1 ? Action.PLACE : Action.NONE;
			case FRAME -> bounds >= 2 ? Action.PLACE : Action.NONE;
			case PYRAMID -> {
				int inset = y - minY;
				yield x >= minX + inset && x <= maxX - inset && z >= minZ + inset && z <= maxZ - inset ? Action.PLACE : Action.NONE;
			}
			case FLATTEN -> y == minY ? Action.PLACE : Action.REMOVE;
		};
	}
}

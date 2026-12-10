package dev.hemicraft.redstone.wire;

/** The three wire families of Project Red. Width and height are in pixels (1/16 block). */
public enum WireKind {
	/** Bare red alloy: reads and powers blocks on every side, strongly powers the block it lies on. */
	RED_ALLOY(2, 2),
	/** Coloured insulated wire: only talks to blocks it points at; joins bundled cables on its colour's channel. */
	INSULATED(4, 3),
	/** 16 channels in one cable; links to insulated wires and to bundled cables of the same colour or neutral. */
	BUNDLED(6, 4);

	private final int width;
	private final int height;

	WireKind(int width, int height) {
		this.width = width;
		this.height = height;
	}

	public int width() {
		return width;
	}

	public int height() {
		return height;
	}
}

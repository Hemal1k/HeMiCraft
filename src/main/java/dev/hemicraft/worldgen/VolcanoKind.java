package dev.hemicraft.worldgen;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/** The kinds of volcano (ADR-0036); each is its own structure, so {@code /locate} can tell them apart. */
public enum VolcanoKind implements StringRepresentable {
	/** A steep giant with a lava lake at the top and streams of lava down its sides. */
	STRATOVOLCANO("stratovolcano", 102, 111, 115, 155, 0.14, 1.15, 0.14, 3, 4),
	/** A wide, gentle dome with a large lava lake and long streams. */
	SHIELD("shield_volcano", 102, 111, 52, 80, 0.24, 0.1, 0.16, 5, 3),
	/** A collapsed summit: a ring of cliffs around a deep lake with a young cone on an island. */
	CALDERA("caldera", 100, 111, 80, 112, 0.42, 0.7, 0.42, 0, 5),
	/** Dead for ages and overgrown; the crater is full of crystals. */
	ANCIENT("ancient_volcano", 92, 110, 85, 130, 0.2, 0.9, 0.22, 0, 9);

	public static final Codec<VolcanoKind> CODEC = StringRepresentable.fromEnum(VolcanoKind::values);

	private final String id;
	public final int minRadius;
	public final int maxRadius;
	public final int minHeight;
	public final int maxHeight;
	/** Crater radius as a share of the radius. */
	final double crater;
	/** How much steeper the top is than the foot; below 0 the sides bulge. */
	final double steepness;
	/** Depth of the lake surface below the rim, as a share of the height. */
	final double lakeDrop;
	/** Most streams of lava. */
	final int streams;
	/** Gem pockets inside the mountain. */
	final int pockets;

	VolcanoKind(String id, int minRadius, int maxRadius, int minHeight, int maxHeight, double crater, double steepness, double lakeDrop,
			int streams, int pockets) {
		this.id = id;
		this.minRadius = minRadius;
		this.maxRadius = maxRadius;
		this.minHeight = minHeight;
		this.maxHeight = maxHeight;
		this.crater = crater;
		this.steepness = steepness;
		this.lakeDrop = lakeDrop;
		this.streams = streams;
		this.pockets = pockets;
	}

	/** Whether there is lava in the crater and a magma chamber below. */
	public boolean active() {
		return this != ANCIENT;
	}

	@Override
	public String getSerializedName() {
		return id;
	}
}

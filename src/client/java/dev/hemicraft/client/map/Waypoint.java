package dev.hemicraft.client.map;

import java.util.Locale;
import net.minecraft.core.BlockPos;

/** A marked place; plain fields because Gson reads and writes it. */
final class Waypoint {
	static final String DEATH = "death";
	/** A destination set from the map: gone once reached. */
	static final String TARGET = "target";

	String name = "";
	String dimension = "";
	int x;
	int y;
	int z;
	int color = 0xFFFFFF;
	boolean hidden;
	/** {@link #DEATH} for the place of the last death, {@link #TARGET} for a destination. */
	String kind = "";

	Waypoint() {
	}

	Waypoint(String name, String dimension, BlockPos pos, int color) {
		this.name = name;
		this.dimension = dimension;
		this.x = pos.getX();
		this.y = pos.getY();
		this.z = pos.getZ();
		this.color = color;
	}

	String initial() {
		String text = name.strip();
		return text.isEmpty() ? "?" : text.substring(0, text.offsetByCodePoints(0, 1)).toUpperCase(Locale.ROOT);
	}
}

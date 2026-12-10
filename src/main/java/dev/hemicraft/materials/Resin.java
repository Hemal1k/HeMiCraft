package dev.hemicraft.materials;

import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/** State of the resin spot on a rubber log. */
public enum Resin implements StringRepresentable {
	NONE, WET, DRY;

	@Override
	public String getSerializedName() {
		return name().toLowerCase(Locale.ROOT);
	}
}

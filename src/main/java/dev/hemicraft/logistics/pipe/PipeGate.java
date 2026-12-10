package dev.hemicraft.logistics.pipe;

import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/**
 * The gate fitted to a pipe (ADR-0018). A sensor gives a full redstone signal while the pipe carries something; a valve
 * closes the pipe while it is powered. Two modes instead of one gate doing both, so a pipe never switches itself.
 */
public enum PipeGate implements StringRepresentable {
	NONE, SENSOR, VALVE;

	@Override
	public String getSerializedName() {
		return name().toLowerCase(Locale.ROOT);
	}

	public String messageKey() {
		return "message.hemicraft.pipe_gate." + getSerializedName();
	}
}

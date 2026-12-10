package dev.hemicraft.machine;

import net.minecraft.world.inventory.ContainerData;

/**
 * Indices of the values a machine syncs to its open screen. Container data travels as 16-bit values, so the 32-bit
 * energy amounts are split into two halves.
 */
public final class MachineData {
	public static final int STORED_LO = 0;
	public static final int STORED_HI = 1;
	public static final int CAPACITY_LO = 2;
	public static final int CAPACITY_HI = 3;
	/** Work or burn progress, 0–1000. */
	public static final int PROGRESS = 4;
	/** Machine-specific number shown on the screen (tenths of EU/t for generators). */
	public static final int RATE = 5;
	/** Machine-specific mode (the redstone mode of processing machines). */
	public static final int MODE = 6;
	public static final int RATE_HI = 7;
	/** {@link MachineSides} of the machine. */
	public static final int SIDES = 8;
	/** Voltage tier of the machine plus one while it refuses energy of a higher one, else 0. */
	public static final int OVERVOLTAGE = 9;
	public static final int COUNT = 10;

	private MachineData() {
	}

	public static int lo(long value) {
		return (int) (clamp(value) & 0xFFFF);
	}

	public static int hi(long value) {
		return (int) ((clamp(value) >>> 16) & 0xFFFF);
	}

	public static long join(ContainerData data, int lo) {
		return (data.get(lo) & 0xFFFFL) | ((data.get(lo + 1) & 0xFFFFL) << 16);
	}

	private static long clamp(long value) {
		return Math.max(0, Math.min(0xFFFF_FFFFL, value));
	}
}

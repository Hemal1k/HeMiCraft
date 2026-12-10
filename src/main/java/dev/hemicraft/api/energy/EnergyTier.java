package dev.hemicraft.api.energy;

/**
 * Voltage tiers (IC2 model, docs/design/energy.md §3). The packet size is both the largest packet a source of this
 * tier emits and the largest packet a sink of this tier survives.
 */
public enum EnergyTier {
	/** Internal tier for very cheap consumers; treated as LV for overvoltage. */
	ULV(8),
	LV(32),
	MV(128),
	HV(512),
	EV(2048),
	IV(8192);

	private final long packet;

	EnergyTier(long packet) {
		this.packet = packet;
	}

	/** Largest packet in EU. */
	public long packet() {
		return packet;
	}

	/** The packet this tier tolerates before overvoltage (ULV counts as LV). */
	public long tolerance() {
		return this == ULV ? LV.packet : packet;
	}

	public EnergyTier up() {
		return this == IV ? IV : values()[ordinal() + 1];
	}

	public EnergyTier down() {
		return this == ULV ? ULV : values()[ordinal() - 1];
	}

	/** Smallest tier whose packet holds {@code amount}; IV for anything larger. */
	public static EnergyTier forPacket(long amount) {
		for (EnergyTier tier : values()) {
			if (amount <= tier.packet) {
				return tier;
			}
		}
		return IV;
	}
}

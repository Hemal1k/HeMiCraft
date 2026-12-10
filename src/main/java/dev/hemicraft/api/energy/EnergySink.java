package dev.hemicraft.api.energy;

/** Something that accepts EU from an energy net on one face. Implementations must not touch the world in these calls. */
public interface EnergySink {
	/** EU this sink still wants this tick (free space, limited by its input rate). */
	long demand();

	/** Tier whose packet size the sink tolerates; larger packets cause overvoltage. */
	EnergyTier sinkTier();

	/** Adds {@code amount} EU (never more than {@link #demand()}); returns the amount actually stored. */
	long accept(long amount);

	/**
	 * A packet larger than {@link EnergyTier#tolerance()} arrived. Called after the net tick, when the world may be
	 * changed; the implementation applies the configured overvoltage behaviour.
	 */
	default void onOvervoltage(long packet) {
	}

	/** False for foreign (non HeMiCraft) storages: they never get overvoltage. */
	default boolean tierChecked() {
		return true;
	}

	/** Identity of the owning block, so a storage block never feeds itself. */
	default Object owner() {
		return this;
	}
}

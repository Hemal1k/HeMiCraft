package dev.hemicraft.api.energy;

/** Something that emits EU into an energy net on one face. Implementations must not touch the world in these calls. */
public interface EnergySource {
	/** EU available this tick (stored energy, limited by the output rate). */
	long offer();

	/** Emission tier: packets are at most {@link EnergyTier#packet()}. */
	EnergyTier sourceTier();

	/** Removes {@code amount} EU (never more than {@link #offer()}) after it was delivered or lost. */
	void draw(long amount);

	default Object owner() {
		return this;
	}
}

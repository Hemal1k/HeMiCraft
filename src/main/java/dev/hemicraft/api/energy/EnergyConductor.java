package dev.hemicraft.api.energy;

/** Implemented by cable blocks. Values are per block of cable. */
public interface EnergyConductor {
	/** Loss per packet per block, in milli-EU (IC2 tin cable 0.2 EU = 200). */
	long lossMilli();

	/** Largest packet the cable carries without burning. */
	long capacity();
}

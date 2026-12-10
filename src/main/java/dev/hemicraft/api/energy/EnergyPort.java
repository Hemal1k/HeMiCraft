package dev.hemicraft.api.energy;

/**
 * Marks blocks without a block entity that pass on the energy of the block next to them (reactor chambers). They answer
 * {@link EnergyApi#SOURCE} on their own faces.
 */
public interface EnergyPort {
}

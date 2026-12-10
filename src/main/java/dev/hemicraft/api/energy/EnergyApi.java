package dev.hemicraft.api.energy;

import dev.hemicraft.HeMiCraft;
import net.fabricmc.fabric.api.lookup.v1.block.BlockApiLookup;
import net.minecraft.core.Direction;

/**
 * Block API lookups for energy endpoints. The direction is the face of the queried block that touches the net
 * (as in Fabric's Transfer API). Cables are not endpoints; they are recognised through {@link EnergyConductor}.
 */
public final class EnergyApi {
	public static final BlockApiLookup<EnergySink, Direction> SINK =
		BlockApiLookup.get(HeMiCraft.id("energy_sink"), EnergySink.class, Direction.class);
	public static final BlockApiLookup<EnergySource, Direction> SOURCE =
		BlockApiLookup.get(HeMiCraft.id("energy_source"), EnergySource.class, Direction.class);

	private EnergyApi() {
	}
}

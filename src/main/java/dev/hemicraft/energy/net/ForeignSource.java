package dev.hemicraft.energy.net;

import dev.hemicraft.api.energy.EnergySource;
import dev.hemicraft.api.energy.EnergyTier;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import team.reborn.energy.api.EnergyStorage;

/**
 * An extract-only Team Reborn storage of another mod (a generator, or the output face of its battery) seen as a source.
 * Its energy travels in LV packets, so a foreign block never burns a cable or blows up a machine (energy.md §5).
 */
record ForeignSource(EnergyStorage storage, Object owner) implements EnergySource {
	/** Upper bound for one tick; the storage itself limits its output rate. */
	private static final long QUERY = EnergyTier.IV.packet();

	@Override
	public long offer() {
		if (Transaction.isOpen()) {
			return 0;
		}
		try (Transaction simulation = Transaction.openOuter()) {
			return storage.extract(QUERY, simulation); // aborted on close
		}
	}

	@Override
	public EnergyTier sourceTier() {
		return EnergyTier.LV;
	}

	@Override
	public void draw(long amount) {
		if (Transaction.isOpen()) {
			return;
		}
		try (Transaction transaction = Transaction.openOuter()) {
			storage.extract(amount, transaction);
			transaction.commit();
		}
	}
}

package dev.hemicraft.energy.net;

import dev.hemicraft.api.energy.EnergySink;
import dev.hemicraft.api.energy.EnergyTier;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import team.reborn.energy.api.EnergyStorage;

/**
 * A Team Reborn storage of another mod seen as a sink. Foreign blocks know nothing about our tiers, so they are
 * treated as tolerating any packet (energy.md §5). 1 EU = 1 TR energy unit.
 */
final class ForeignSink implements EnergySink {
	/** Upper bound for one demand query (the largest packet of our highest tier, times four). */
	private static final long QUERY = EnergyTier.IV.packet() * 4;

	private final EnergyStorage storage;
	private final Object owner;

	ForeignSink(EnergyStorage storage, Object owner) {
		this.storage = storage;
		this.owner = owner;
	}

	@Override
	public long demand() {
		if (Transaction.isOpen()) {
			return 0;
		}
		try (Transaction simulation = Transaction.openOuter()) {
			return storage.insert(QUERY, simulation); // aborted on close
		}
	}

	@Override
	public EnergyTier sinkTier() {
		return EnergyTier.IV;
	}

	@Override
	public long accept(long amount) {
		if (Transaction.isOpen()) {
			return 0;
		}
		try (Transaction transaction = Transaction.openOuter()) {
			long inserted = storage.insert(amount, transaction);
			transaction.commit();
			return inserted;
		}
	}

	@Override
	public boolean tierChecked() {
		return false;
	}

	@Override
	public Object owner() {
		return owner;
	}
}

package dev.hemicraft.machine;

import dev.hemicraft.api.energy.EnergySink;
import dev.hemicraft.api.energy.EnergySource;
import dev.hemicraft.api.energy.EnergyTier;
import java.util.function.LongConsumer;
import java.util.function.LongSupplier;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.fabricmc.fabric.api.transfer.v1.transaction.base.SnapshotParticipant;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import team.reborn.energy.api.EnergyStorage;

/**
 * EU storage of a block entity, with per-tick input/output limits. Exposes the same energy as our net
 * {@link EnergySink}/{@link EnergySource} and as Team Reborn {@link EnergyStorage}s. The TR side is capped per tick
 * at our tier rates and never causes overvoltage (energy.md §5).
 */
public final class EnergyBuffer {
	private long capacity;
	private EnergyTier inputTier;
	private long maxInput;
	private EnergyTier outputTier;
	private long maxOutput;
	private final Object owner;
	private final LongSupplier gameTime;
	private final Runnable onChange;
	private LongConsumer overvoltageHandler = packet -> {
	};

	private long stored;
	private long received;
	private long emitted;
	private long lastTick = Long.MIN_VALUE;

	public final EnergySink sink = new Sink();
	public final EnergySource source = new Source();
	private final Participant participant = new Participant();

	/**
	 * @param owner     identity of the owning block entity (a storage block never feeds itself)
	 * @param gameTime  supplier of the level's game time, used to reset the per-tick counters
	 * @param onChange  called after the stored amount changed (usually {@code setChanged})
	 */
	public EnergyBuffer(long capacity, EnergyTier inputTier, long maxInput, EnergyTier outputTier, long maxOutput, Object owner,
			LongSupplier gameTime, Runnable onChange) {
		this.capacity = capacity;
		this.inputTier = inputTier;
		this.maxInput = maxInput;
		this.outputTier = outputTier;
		this.maxOutput = maxOutput;
		this.owner = owner;
		this.gameTime = gameTime;
		this.onChange = onChange;
	}

	/** Changes the rates (transformers switching between step-up and step-down). */
	public void setRates(EnergyTier inputTier, long maxInput, EnergyTier outputTier, long maxOutput) {
		this.inputTier = inputTier;
		this.maxInput = maxInput;
		this.outputTier = outputTier;
		this.maxOutput = maxOutput;
	}

	/** Changes the capacity (energy storage upgrades); excess energy is lost. */
	public void setCapacity(long capacity) {
		this.capacity = Math.max(1, capacity);
		stored = Math.min(stored, this.capacity);
	}

	public EnergyBuffer onOvervoltage(LongConsumer handler) {
		this.overvoltageHandler = handler;
		return this;
	}

	private void refresh() {
		long now = gameTime.getAsLong();
		if (now != lastTick) {
			lastTick = now;
			received = 0;
			emitted = 0;
		}
	}

	public long stored() {
		return stored;
	}

	public long capacity() {
		return capacity;
	}

	public EnergyTier inputTier() {
		return inputTier;
	}

	public EnergyTier outputTier() {
		return outputTier;
	}

	public long maxInput() {
		return maxInput;
	}

	public long maxOutput() {
		return maxOutput;
	}

	/** Free space limited by this tick's remaining input allowance. */
	public long inputRoom() {
		refresh();
		return Math.max(0, Math.min(capacity - stored, maxInput - received));
	}

	/** Stored energy limited by this tick's remaining output allowance. */
	public long outputAvailable() {
		refresh();
		return Math.max(0, Math.min(stored, maxOutput - emitted));
	}

	/** Adds energy from inside the block (generators, discharged batteries); ignores the input limit. */
	public long generate(long amount) {
		long added = Math.max(0, Math.min(amount, capacity - stored));
		if (added > 0) {
			stored += added;
			onChange.run();
		}
		return added;
	}

	/** Uses energy inside the block (machines, charged items); returns false and uses nothing if not enough is stored. */
	public boolean consume(long amount) {
		if (amount > stored) {
			return false;
		}
		stored -= amount;
		if (amount > 0) {
			onChange.run();
		}
		return true;
	}

	/** Removes up to {@code amount} (for charging items); ignores the output limit. */
	public long take(long amount) {
		long taken = Math.max(0, Math.min(amount, stored));
		if (taken > 0) {
			stored -= taken;
			onChange.run();
		}
		return taken;
	}

	public void setStored(long amount) {
		stored = Math.max(0, Math.min(capacity, amount));
	}

	/** Fill level 0–15 for comparators. */
	public int comparatorLevel() {
		return stored <= 0 ? 0 : 1 + (int) (14L * stored / capacity);
	}

	public void save(ValueOutput output) {
		output.putLong("energy", stored);
	}

	public void load(ValueInput input) {
		setStored(input.getLongOr("energy", 0));
	}

	/** A Team Reborn view; {@code insert}/{@code extract} pick which directions the face allows. */
	public EnergyStorage trStorage(boolean insert, boolean extract) {
		return new TrView(insert, extract);
	}

	private final class Sink implements EnergySink {
		@Override
		public long demand() {
			return inputRoom();
		}

		@Override
		public EnergyTier sinkTier() {
			return inputTier;
		}

		@Override
		public long accept(long amount) {
			long accepted = Math.min(amount, inputRoom());
			if (accepted > 0) {
				stored += accepted;
				received += accepted;
				onChange.run();
			}
			return accepted;
		}

		@Override
		public void onOvervoltage(long packet) {
			overvoltageHandler.accept(packet);
		}

		@Override
		public Object owner() {
			return owner;
		}
	}

	private final class Source implements EnergySource {
		@Override
		public long offer() {
			return outputAvailable();
		}

		@Override
		public EnergyTier sourceTier() {
			return outputTier;
		}

		@Override
		public void draw(long amount) {
			long drawn = Math.min(amount, stored);
			if (drawn > 0) {
				stored -= drawn;
				emitted += drawn;
				onChange.run();
			}
		}

		@Override
		public Object owner() {
			return owner;
		}
	}

	private record Snapshot(long stored, long received, long emitted) {
	}

	private final class Participant extends SnapshotParticipant<Snapshot> {
		@Override
		protected Snapshot createSnapshot() {
			return new Snapshot(stored, received, emitted);
		}

		@Override
		protected void readSnapshot(Snapshot snapshot) {
			stored = snapshot.stored();
			received = snapshot.received();
			emitted = snapshot.emitted();
		}

		@Override
		protected void onFinalCommit() {
			onChange.run();
		}
	}

	private final class TrView implements EnergyStorage {
		private final boolean insert;
		private final boolean extract;

		TrView(boolean insert, boolean extract) {
			this.insert = insert;
			this.extract = extract;
		}

		@Override
		public boolean supportsInsertion() {
			return insert;
		}

		@Override
		public long insert(long maxAmount, TransactionContext transaction) {
			if (!insert) {
				return 0;
			}
			long amount = Math.min(maxAmount, inputRoom());
			if (amount > 0) {
				participant.updateSnapshots(transaction);
				stored += amount;
				received += amount;
			}
			return amount;
		}

		@Override
		public boolean supportsExtraction() {
			return extract;
		}

		@Override
		public long extract(long maxAmount, TransactionContext transaction) {
			if (!extract) {
				return 0;
			}
			long amount = Math.min(maxAmount, outputAvailable());
			if (amount > 0) {
				participant.updateSnapshots(transaction);
				stored -= amount;
				emitted += amount;
			}
			return amount;
		}

		@Override
		public long getAmount() {
			return stored;
		}

		@Override
		public long getCapacity() {
			return capacity;
		}
	}
}

package dev.hemicraft.energy.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.hemicraft.api.energy.EnergySink;
import dev.hemicraft.api.energy.EnergySource;
import dev.hemicraft.api.energy.EnergyTier;
import org.junit.jupiter.api.Test;

final class EnergyNetSolverTest {
	private static final long TIN_LOSS = 200;
	private static final long TIN_CAPACITY = 32;

	static final class Source implements EnergySource {
		long stored;
		final long rate;
		final EnergyTier tier;
		Object owner = this;

		Source(long stored, long rate, EnergyTier tier) {
			this.stored = stored;
			this.rate = rate;
			this.tier = tier;
		}

		@Override
		public long offer() {
			return Math.min(stored, rate);
		}

		@Override
		public EnergyTier sourceTier() {
			return tier;
		}

		@Override
		public void draw(long amount) {
			stored -= amount;
		}

		@Override
		public Object owner() {
			return owner;
		}
	}

	static final class Sink implements EnergySink {
		long stored;
		final long capacity;
		final EnergyTier tier;
		Object owner = this;

		Sink(long capacity, EnergyTier tier) {
			this.capacity = capacity;
			this.tier = tier;
		}

		@Override
		public long demand() {
			return capacity - stored;
		}

		@Override
		public EnergyTier sinkTier() {
			return tier;
		}

		@Override
		public long accept(long amount) {
			stored += amount;
			return amount;
		}

		@Override
		public Object owner() {
			return owner;
		}
	}

	/** A straight line of {@code length} cables; returns the builder with the line connected (cable 0 … length-1). */
	private static EnergyNetSolver.Builder line(int length, long loss, long capacity) {
		EnergyNetSolver.Builder builder = new EnergyNetSolver.Builder();
		for (int i = 0; i < length; i++) {
			builder.cable(loss, capacity);
			if (i > 0) {
				builder.connect(i - 1, i);
			}
		}
		return builder;
	}

	@Test
	void lossIsPerPacketAndBlock() {
		Source source = new Source(10_000, 32, EnergyTier.LV);
		Sink sink = new Sink(10_000, EnergyTier.LV);
		EnergyNetSolver solver = line(10, TIN_LOSS, TIN_CAPACITY).source(0, source).sink(9, sink).build();
		EnergyNetSolver.TickResult result = solver.tick(true, true);
		assertEquals(30, sink.stored, "10 tin cables lose 2 EU per 32 EU packet");
		assertEquals(30, result.delivered);
		assertEquals(2, result.lost);
		assertEquals(10_000 - 32, source.stored);
		assertTrue(result.overvoltages.isEmpty());
	}

	@Test
	void fractionalLossAccumulates() {
		Source source = new Source(100_000, 32, EnergyTier.LV);
		Sink sink = new Sink(100_000, EnergyTier.LV);
		// 4 glass fibre cables: 4 × 0.025 = 0.1 EU per packet → 1 EU lost every 10 packets.
		EnergyNetSolver solver = line(4, 25, 8192).source(0, source).sink(3, sink).build();
		long lost = 0;
		for (int i = 0; i < 10; i++) {
			lost += solver.tick(true, true).lost;
		}
		assertEquals(1, lost);
		assertEquals(319, sink.stored);
	}

	@Test
	void nearestSinkIsServedFirst() {
		Source source = new Source(1_000, 32, EnergyTier.LV);
		Sink far = new Sink(1_000, EnergyTier.LV);
		Sink near = new Sink(20, EnergyTier.LV);
		EnergyNetSolver solver = line(6, TIN_LOSS, TIN_CAPACITY).source(0, source).sink(5, far).sink(1, near).build();
		assertSame(near, solver.routesOf(0).getFirst().sink());
		solver.tick(true, true);
		assertEquals(20, near.stored);
		assertTrue(far.stored > 0 && far.stored < 12, "the rest goes to the far sink minus its loss");
	}

	@Test
	void overvoltageIsReported() {
		Source source = new Source(10_000, 128, EnergyTier.MV);
		Sink sink = new Sink(10_000, EnergyTier.LV);
		EnergyNetSolver solver = line(1, 200, 128).source(0, source).sink(0, sink).build();
		EnergyNetSolver.TickResult result = solver.tick(true, true);
		assertEquals(1, result.overvoltages.size());
		assertEquals(128, result.overvoltages.getFirst().packet());
		assertTrue(solver.tick(false, true).overvoltages.isEmpty(), "IGNORE mode reports nothing");
	}

	@Test
	void sinksCanRefuseOvervoltage() {
		Source source = new Source(10_000, 128, EnergyTier.MV);
		Sink sink = new Sink(10_000, EnergyTier.LV);
		EnergyNetSolver.TickResult result = line(1, 200, 128).source(0, source).sink(0, sink).build().tick(true, true, true);
		assertEquals(1, result.overvoltages.size());
		assertEquals(0, sink.stored);
	}

	@Test
	void ulvSinkToleratesLvPackets() {
		Source source = new Source(10_000, 32, EnergyTier.LV);
		Sink sink = new Sink(10_000, EnergyTier.ULV);
		EnergyNetSolver solver = line(1, 200, 32).source(0, source).sink(0, sink).build();
		assertTrue(solver.tick(true, true).overvoltages.isEmpty());
	}

	@Test
	void overloadedCableBurnsTheWeakest() {
		Source source = new Source(10_000, 128, EnergyTier.MV);
		Sink sink = new Sink(10_000, EnergyTier.MV);
		EnergyNetSolver.Builder builder = new EnergyNetSolver.Builder();
		int a = builder.cable(200, 128);
		int b = builder.cable(200, TIN_CAPACITY);
		int c = builder.cable(200, 128);
		builder.connect(a, b).connect(b, c).source(a, source).sink(c, sink);
		EnergyNetSolver.TickResult result = builder.build().tick(true, true);
		assertEquals(1, result.burntCables.size());
		assertEquals(b, result.burntCables.getFirst());
		assertEquals(0, sink.stored);

		Sink other = new Sink(10_000, EnergyTier.MV);
		EnergyNetSolver.Builder noBurn = new EnergyNetSolver.Builder();
		int x = noBurn.cable(200, TIN_CAPACITY);
		noBurn.source(x, source).sink(x, other);
		assertTrue(noBurn.build().tick(true, false).burntCables.isEmpty(), "cableBurn=false never burns");
		assertTrue(other.stored > 0);
	}

	@Test
	void storageNeverFeedsItself() {
		Object block = new Object();
		Source out = new Source(1_000, 32, EnergyTier.LV);
		Sink in = new Sink(1_000, EnergyTier.LV);
		out.owner = block;
		in.owner = block;
		EnergyNetSolver solver = line(2, TIN_LOSS, TIN_CAPACITY).source(0, out).sink(1, in).build();
		solver.tick(true, true);
		assertEquals(0, in.stored);
		assertEquals(1_000, out.stored);
	}

	@Test
	void directNeighboursNeedNoCable() {
		Source source = new Source(1_000, 32, EnergyTier.LV);
		Sink sink = new Sink(1_000, EnergyTier.LV);
		EnergyNetSolver solver = new EnergyNetSolver.Builder().direct(source, sink).build();
		solver.tick(true, true);
		assertEquals(32, sink.stored);
	}

	@Test
	void sinkDemandLimitsTransfer() {
		Source source = new Source(1_000, 32, EnergyTier.LV);
		Sink sink = new Sink(10, EnergyTier.LV);
		EnergyNetSolver solver = line(1, TIN_LOSS, TIN_CAPACITY).source(0, source).sink(0, sink).build();
		solver.tick(true, true);
		assertEquals(10, sink.stored);
		assertEquals(1_000 - 10, source.stored, "0.2 EU loss stays in the route remainder until it adds up to 1 EU");
	}

	@Test
	void sinkTooFarAwayGetsNothing() {
		Source source = new Source(1_000, 8, EnergyTier.ULV);
		Sink sink = new Sink(1_000, EnergyTier.LV);
		// 50 tin cables lose 10 EU per packet, more than the 8 EU packet.
		EnergyNetSolver solver = line(50, TIN_LOSS, TIN_CAPACITY).source(0, source).sink(49, sink).build();
		solver.tick(true, true);
		assertEquals(0, sink.stored);
		assertEquals(1_000, source.stored);
	}

	@Test
	void disconnectedSinkHasNoRoute() {
		Source source = new Source(1_000, 32, EnergyTier.LV);
		Sink sink = new Sink(1_000, EnergyTier.LV);
		EnergyNetSolver.Builder builder = new EnergyNetSolver.Builder();
		int a = builder.cable(TIN_LOSS, TIN_CAPACITY);
		int b = builder.cable(TIN_LOSS, TIN_CAPACITY);
		EnergyNetSolver solver = builder.source(a, source).sink(b, sink).build();
		assertTrue(solver.routesOf(0).isEmpty());
	}

	@Test
	void tierHelpers() {
		assertEquals(EnergyTier.MV, EnergyTier.forPacket(100));
		assertEquals(EnergyTier.IV, EnergyTier.forPacket(1_000_000));
		assertEquals(EnergyTier.HV, EnergyTier.MV.up());
		assertEquals(EnergyTier.ULV, EnergyTier.ULV.down());
		assertEquals(32, EnergyTier.ULV.tolerance());
	}
}

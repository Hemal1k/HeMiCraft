package dev.hemicraft.redstone;

import static dev.hemicraft.redstone.gate.GateKind.B;
import static dev.hemicraft.redstone.gate.GateKind.F;
import static dev.hemicraft.redstone.gate.GateKind.L;
import static dev.hemicraft.redstone.gate.GateKind.R;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.hemicraft.redstone.gate.GateKind;
import dev.hemicraft.redstone.gate.GateLogic;
import org.junit.jupiter.api.Test;

class GateLogicTest {
	private static final GateLogic.Env ENV = new GateLogic.Env() {
		@Override
		public int light(int mode) {
			return mode == 0 ? 12 : 4;
		}

		@Override
		public boolean raining() {
			return true;
		}

		@Override
		public int random() {
			return 0b1011;
		}
	};

	/** Inputs as a side mask, all at full strength. */
	private static int[] in(int mask) {
		int[] in = new int[4];
		for (int side = 0; side < 4; side++) {
			in[side] = (mask & 1 << side) != 0 ? 15 : 0;
		}
		return in;
	}

	private static int run(GateKind kind, int shape, int inputs) {
		GateLogic.State s = new GateLogic.State();
		GateLogic.update(kind, shape, s, in(inputs), 0, ENV);
		return s.outputMask();
	}

	@Test
	void combinationalTruthTables() {
		int[] all = {0, R, B, L, R | B, R | L, B | L, R | B | L};
		for (int inputs : all) {
			int count = Integer.bitCount(inputs);
			assertEquals(count > 0 ? F : 0, run(GateKind.OR, 0, inputs), "OR " + inputs);
			assertEquals(count == 0 ? F : 0, run(GateKind.NOR, 0, inputs), "NOR " + inputs);
			assertEquals(count == 3 ? F : 0, run(GateKind.AND, 0, inputs), "AND " + inputs);
			assertEquals(count == 3 ? 0 : F, run(GateKind.NAND, 0, inputs), "NAND " + inputs);
			boolean xor = ((inputs & R) != 0) ^ ((inputs & L) != 0);
			assertEquals(xor ? F : 0, run(GateKind.XOR, 0, inputs), "XOR " + inputs);
			assertEquals(xor ? 0 : F, run(GateKind.XNOR, 0, inputs), "XNOR " + inputs);
			boolean back = (inputs & B) != 0;
			assertEquals(back ? 0 : F | R | L, run(GateKind.NOT, 0, inputs), "NOT " + inputs);
			assertEquals(back ? F | R | L : 0, run(GateKind.BUFFER, 0, inputs), "BUFFER " + inputs);
			boolean mux = back ? (inputs & L) != 0 : (inputs & R) != 0;
			assertEquals(mux ? F : 0, run(GateKind.MULTIPLEXER, 0, inputs), "MUX " + inputs);
		}
	}

	@Test
	void disabledSidesAreIgnored() {
		// AND with the left input off (shape bit 2): right and back are enough
		assertEquals(F, run(GateKind.AND, 0b100, R | B));
		assertEquals(R | B, GateKind.AND.inputs(0b100));
		// NOT with the right output off
		assertEquals(F | L, run(GateKind.NOT, 1, 0));
	}

	@Test
	void rsLatchHoldsAndBothInputsBlank() {
		GateLogic.State s = new GateLogic.State();
		GateLogic.update(GateKind.RS_LATCH, 0, s, in(L), 0, ENV);
		assertEquals(F, s.outputMask());
		GateLogic.update(GateKind.RS_LATCH, 0, s, in(0), 1, ENV);
		assertEquals(F, s.outputMask(), "holds after set");
		GateLogic.update(GateKind.RS_LATCH, 0, s, in(R), 2, ENV);
		assertEquals(B, s.outputMask(), "reset");
		GateLogic.update(GateKind.RS_LATCH, 0, s, in(R | L), 3, ENV);
		assertEquals(0, s.outputMask(), "both");
	}

	@Test
	void toggleLatchFlipsOnRisingEdges() {
		GateLogic.State s = new GateLogic.State();
		GateLogic.update(GateKind.TOGGLE_LATCH, 0, s, in(0), 0, ENV);
		assertEquals(B, s.outputMask());
		GateLogic.update(GateKind.TOGGLE_LATCH, 0, s, in(L), 1, ENV);
		assertEquals(F, s.outputMask());
		GateLogic.update(GateKind.TOGGLE_LATCH, 0, s, in(L), 2, ENV);
		assertEquals(F, s.outputMask(), "held input does not toggle again");
		GateLogic.update(GateKind.TOGGLE_LATCH, 0, s, in(0), 3, ENV);
		GateLogic.update(GateKind.TOGGLE_LATCH, 0, s, in(R), 4, ENV);
		assertEquals(B, s.outputMask());
		GateLogic.toggle(s);
		assertEquals(F, s.outputMask(), "by hand");
	}

	@Test
	void transparentLatchFollowsOnlyWhileEnabled() {
		GateLogic.State s = new GateLogic.State();
		GateLogic.update(GateKind.TRANSPARENT_LATCH, 0, s, in(B | L), 0, ENV);
		assertEquals(F, s.outputMask());
		GateLogic.update(GateKind.TRANSPARENT_LATCH, 0, s, in(0), 1, ENV);
		assertEquals(F, s.outputMask(), "held while disabled");
		GateLogic.update(GateKind.TRANSPARENT_LATCH, 0, s, in(L), 2, ENV);
		assertEquals(0, s.outputMask());
	}

	@Test
	void pulseFormerMakesOneShortPulse() {
		GateLogic.State s = new GateLogic.State();
		GateLogic.update(GateKind.PULSE, 0, s, in(B), 10, ENV);
		assertEquals(F, s.outputMask());
		assertEquals(12, s.wake);
		GateLogic.update(GateKind.PULSE, 0, s, in(B), 12, ENV);
		assertEquals(0, s.outputMask(), "off after two ticks although the input stays on");
		assertEquals(-1, s.wake);
	}

	@Test
	void timerPulsesUntilLocked() {
		GateLogic.State s = new GateLogic.State();
		int interval = GateLogic.interval(GateLogic.DEFAULT_INTERVAL);
		GateLogic.update(GateKind.TIMER, GateLogic.DEFAULT_INTERVAL, s, in(0), 0, ENV);
		assertEquals(0, s.outputMask());
		assertEquals(interval, s.wake);
		GateLogic.update(GateKind.TIMER, GateLogic.DEFAULT_INTERVAL, s, in(0), s.wake, ENV);
		assertEquals(F | R | L, s.outputMask());
		GateLogic.update(GateKind.TIMER, GateLogic.DEFAULT_INTERVAL, s, in(0), s.wake, ENV);
		assertEquals(0, s.outputMask());
		assertEquals(interval * 2, s.wake, "the period stays the interval");
		GateLogic.update(GateKind.TIMER, GateLogic.DEFAULT_INTERVAL, s, in(B), 50, ENV);
		assertEquals(-1, s.wake, "locked");
	}

	@Test
	void sequencerGoesRound() {
		GateLogic.State s = new GateLogic.State();
		GateLogic.update(GateKind.SEQUENCER, 0, s, in(0), 0, ENV);
		assertEquals(F, s.outputMask());
		int[] order = {R, B, L, F};
		for (int expected : order) {
			GateLogic.update(GateKind.SEQUENCER, 0, s, in(0), s.wake, ENV);
			assertEquals(expected, s.outputMask());
		}
	}

	@Test
	void counterCountsBetweenZeroAndMax() {
		GateLogic.State s = new GateLogic.State();
		int shape = 0; // max 2
		GateLogic.update(GateKind.COUNTER, shape, s, in(0), 0, ENV);
		assertEquals(B, s.outputMask());
		for (int i = 0; i < 3; i++) {
			GateLogic.update(GateKind.COUNTER, shape, s, in(L), i * 2 + 1, ENV);
			GateLogic.update(GateKind.COUNTER, shape, s, in(0), i * 2 + 2, ENV);
		}
		assertEquals(2, s.mem, "clamped at max");
		assertEquals(F, s.outputMask());
		GateLogic.update(GateKind.COUNTER, shape, s, in(R), 10, ENV);
		assertEquals(0, s.outputMask());
	}

	@Test
	void stateCellCountsThenPulses() {
		GateLogic.State s = new GateLogic.State();
		GateLogic.update(GateKind.STATE_CELL, 0, s, in(B), 0, ENV);
		assertEquals(L, s.outputMask());
		GateLogic.update(GateKind.STATE_CELL, 0, s, in(0), s.wake, ENV);
		assertEquals(F, s.outputMask());
		GateLogic.update(GateKind.STATE_CELL, 0, s, in(0), s.wake, ENV);
		assertEquals(0, s.outputMask());
	}

	@Test
	void synchronizerWaitsForBothSides() {
		GateLogic.State s = new GateLogic.State();
		GateLogic.update(GateKind.SYNCHRONIZER, 0, s, in(L), 0, ENV);
		assertEquals(0, s.outputMask());
		GateLogic.update(GateKind.SYNCHRONIZER, 0, s, in(0), 1, ENV);
		GateLogic.update(GateKind.SYNCHRONIZER, 0, s, in(R), 2, ENV);
		assertEquals(F, s.outputMask());
		GateLogic.update(GateKind.SYNCHRONIZER, 0, s, in(R), s.wake, ENV);
		assertEquals(0, s.outputMask());
	}

	@Test
	void comparatorComparesAndSubtracts() {
		GateLogic.State s = new GateLogic.State();
		int[] in = {0, 5, 12, 3};
		GateLogic.update(GateKind.COMPARATOR, 0, s, in, 0, ENV);
		assertEquals(12, s.out[GateKind.FRONT]);
		GateLogic.update(GateKind.COMPARATOR, 1, s, in, 0, ENV);
		assertEquals(7, s.out[GateKind.FRONT]);
		in[GateKind.RIGHT] = 13;
		GateLogic.update(GateKind.COMPARATOR, 0, s, in, 0, ENV);
		assertEquals(0, s.out[GateKind.FRONT]);
	}

	@Test
	void sensorsAndRandomizer() {
		GateLogic.State s = new GateLogic.State();
		GateLogic.update(GateKind.LIGHT_SENSOR, 0, s, in(0), 0, ENV);
		assertEquals(12, s.out[GateKind.FRONT]);
		assertTrue(s.wake > 0, "sensors keep polling");
		assertEquals(F | R | B | L, run(GateKind.RAIN_SENSOR, 0, 0));
		// random bits 1011 → front, right, (back is not an output), left
		assertEquals(F | R | L, run(GateKind.RANDOMIZER, 0, B));
		assertEquals(0, run(GateKind.RANDOMIZER, 0, 0));
	}

	@Test
	void repeaterDelayFollowsShape() {
		assertEquals(2, GateLogic.inputDelay(GateKind.REPEATER, 0));
		assertEquals(16, GateLogic.inputDelay(GateKind.REPEATER, 4));
		assertEquals(2, GateLogic.inputDelay(GateKind.AND, 3));
	}
}

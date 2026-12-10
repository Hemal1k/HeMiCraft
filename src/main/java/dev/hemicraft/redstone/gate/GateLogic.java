package dev.hemicraft.redstone.gate;

import static dev.hemicraft.redstone.gate.GateKind.BACK;
import static dev.hemicraft.redstone.gate.GateKind.FRONT;
import static dev.hemicraft.redstone.gate.GateKind.LEFT;
import static dev.hemicraft.redstone.gate.GateKind.RIGHT;

import java.util.Arrays;

/**
 * Pure gate behaviour (no world access, unit tested). The gate part reads its four inputs (vanilla strength 0–15),
 * calls {@link #update} when an input changed (after {@link #inputDelay}) or when {@link State#wake} is reached, and
 * sends {@link State#out} back out as redstone.
 */
public final class GateLogic {
	public static final int ON = 15;
	/** Repeater delays in ticks. */
	public static final int[] REPEATER_DELAYS = {2, 4, 6, 8, 16, 32, 64, 128, 256, 512, 1024};
	/** Timer, sequencer and state cell intervals in ticks. */
	public static final int[] INTERVALS = {4, 8, 10, 20, 40, 60, 100, 200, 400, 1200};
	public static final int DEFAULT_INTERVAL = 3;
	public static final int[] COUNTER_MAX = {2, 4, 5, 8, 10, 16, 32, 64};
	public static final int DEFAULT_COUNTER = 4;
	/** Length of the pulses of the pulse former, timer, state cell and synchronizer. */
	public static final int PULSE = 2;
	/** How often sensors look at the world. */
	public static final int SENSOR_PERIOD = 10;

	private GateLogic() {
	}

	/** What a sensor gate may ask about its surroundings. */
	public interface Env {
		/** Light level for the light sensor's mode (0 sky, 1 block, 2 both). */
		int light(int mode);

		boolean raining();

		/** A random int (randomizer). */
		int random();
	}

	/** Saved per gate. */
	public static final class State {
		public final int[] out = new int[4];
		/** Digital inputs seen at the last update, for edge detection. */
		public int lastIn;
		/** Latch bit, toggle state, counter value, sequencer position or synchronizer flags. */
		public int mem;
		/** 1 while a pulse or a timed phase is running. */
		public int phase;
		/** Game time of the next timed update, or -1. */
		public long wake = -1;

		public int outputMask() {
			int mask = 0;
			for (int side = 0; side < 4; side++) {
				if (out[side] > 0) {
					mask |= 1 << side;
				}
			}
			return mask;
		}
	}

	/** Ticks between an input change and the gate's reaction. */
	public static int inputDelay(GateKind kind, int shape) {
		return kind == GateKind.REPEATER ? REPEATER_DELAYS[Math.floorMod(shape, REPEATER_DELAYS.length)] : 2;
	}

	/** Digital input mask: bit {@code 1 << side} for each enabled input above 0. */
	public static int digital(GateKind kind, int shape, int[] in) {
		int enabled = kind.inputs(shape);
		int mask = 0;
		for (int side = 0; side < 4; side++) {
			if ((enabled & 1 << side) != 0 && in[side] > 0) {
				mask |= 1 << side;
			}
		}
		return mask;
	}

	/** Recomputes the outputs from the inputs {@code in} at game time {@code now}. */
	public static void update(GateKind kind, int shape, State s, int[] in, long now, Env env) {
		int d = digital(kind, shape, in);
		int rising = d & ~s.lastIn;
		boolean due = s.wake >= 0 && now >= s.wake;
		if (due) {
			s.wake = -1;
		}
		int outputs = kind.outputs(shape);
		int[] out = s.out;
		switch (kind) {
			case OR, NOR, AND, NAND -> {
				int enabled = kind.inputs(shape);
				boolean value = switch (kind) {
					case OR -> d != 0;
					case NOR -> d == 0;
					case AND -> d == enabled;
					default -> d != enabled;
				};
				set(out, outputs, value);
			}
			case XOR, XNOR -> set(out, outputs, (bit(d, RIGHT) ^ bit(d, LEFT)) == (kind == GateKind.XOR));
			case NOT -> set(out, outputs, !bit(d, BACK));
			case BUFFER, REPEATER -> set(out, outputs, bit(d, BACK));
			case MULTIPLEXER -> set(out, outputs, bit(d, BACK) ? bit(d, LEFT) : bit(d, RIGHT));
			case PULSE -> {
				if ((rising & GateKind.B) != 0 && s.phase == 0) {
					s.phase = 1;
					s.wake = now + PULSE;
				} else if (due) {
					s.phase = 0;
				}
				set(out, outputs, s.phase == 1);
			}
			case RANDOMIZER -> {
				if (bit(d, BACK)) {
					if (due || (rising & GateKind.B) != 0) {
						int bits = env.random();
						Arrays.fill(out, 0);
						for (int side : new int[] {FRONT, RIGHT, LEFT}) {
							out[side] = (bits >> side & 1) != 0 ? ON : 0;
						}
					}
					s.wake = now + PULSE;
				} else {
					Arrays.fill(out, 0);
				}
			}
			case RS_LATCH -> {
				int set = shape == 0 ? LEFT : RIGHT;
				int reset = shape == 0 ? RIGHT : LEFT;
				if (bit(d, set) && !bit(d, reset)) {
					s.mem = 1;
				} else if (bit(d, reset) && !bit(d, set)) {
					s.mem = 0;
				}
				boolean both = bit(d, set) && bit(d, reset);
				out[FRONT] = !both && s.mem == 1 ? ON : 0;
				out[BACK] = !both && s.mem == 0 ? ON : 0;
			}
			case TOGGLE_LATCH -> {
				if ((rising & (GateKind.L | GateKind.R)) != 0) {
					s.mem ^= 1;
				}
				latchOut(out, s.mem);
			}
			case TRANSPARENT_LATCH -> {
				if (bit(d, shape == 0 ? LEFT : RIGHT)) {
					s.mem = bit(d, BACK) ? 1 : 0;
				}
				set(out, outputs, s.mem == 1);
			}
			case LIGHT_SENSOR -> {
				int level = Math.clamp(env.light(shape), 0, 15);
				fill(out, outputs, level);
				s.wake = now + SENSOR_PERIOD;
			}
			case RAIN_SENSOR -> {
				set(out, outputs, env.raining());
				s.wake = now + SENSOR_PERIOD;
			}
			case TIMER -> {
				if (bit(d, BACK)) {
					s.phase = 0;
					s.wake = -1;
				} else if (due) {
					s.phase ^= 1;
					s.wake = now + (s.phase == 1 ? PULSE : Math.max(1, interval(shape) - PULSE));
				} else if (s.wake < 0) {
					s.wake = now + interval(shape);
				}
				set(out, outputs, s.phase == 1);
			}
			case SEQUENCER -> {
				if (due) {
					s.mem = (s.mem + 1) & 3;
				}
				if (s.wake < 0) {
					s.wake = now + interval(shape);
				}
				Arrays.fill(out, 0);
				out[s.mem] = ON;
			}
			case COUNTER -> {
				int max = COUNTER_MAX[Math.floorMod(shape, COUNTER_MAX.length)];
				if ((rising & GateKind.L) != 0) {
					s.mem = Math.min(max, s.mem + 1);
				}
				if ((rising & GateKind.R) != 0) {
					s.mem = Math.max(0, s.mem - 1);
				}
				s.mem = Math.min(s.mem, max);
				out[FRONT] = s.mem == max ? ON : 0;
				out[BACK] = s.mem == 0 ? ON : 0;
			}
			case STATE_CELL -> {
				// phase 0 idle, 1 counting (left on), 2 pulse (front on)
				if (due) {
					if (s.phase == 1) {
						s.phase = 2;
						s.wake = now + PULSE;
					} else {
						s.phase = 0;
					}
				}
				if ((rising & GateKind.B) != 0 && s.phase == 0) {
					s.phase = 1;
					s.wake = now + interval(shape);
				}
				out[LEFT] = s.phase == 1 ? ON : 0;
				out[FRONT] = s.phase == 2 ? ON : 0;
			}
			case SYNCHRONIZER -> {
				if (due) {
					s.phase = 0;
				}
				if (bit(d, BACK)) {
					s.mem = 0;
				} else {
					if ((rising & GateKind.L) != 0) {
						s.mem |= 1;
					}
					if ((rising & GateKind.R) != 0) {
						s.mem |= 2;
					}
					if (s.mem == 3) {
						s.mem = 0;
						s.phase = 1;
						s.wake = now + PULSE;
					}
				}
				set(out, outputs, s.phase == 1);
			}
			case COMPARATOR -> {
				int side = Math.max(in[LEFT], in[RIGHT]);
				int back = in[BACK];
				out[FRONT] = shape == 0 ? (back >= side ? back : 0) : Math.max(0, back - side);
			}
		}
		s.lastIn = d;
	}

	/** Right-click action of the toggle latch: flips it by hand. */
	public static void toggle(State s) {
		s.mem ^= 1;
		latchOut(s.out, s.mem);
	}

	private static void latchOut(int[] out, int mem) {
		out[FRONT] = mem == 1 ? ON : 0;
		out[BACK] = mem == 0 ? ON : 0;
	}

	public static int interval(int shape) {
		return INTERVALS[Math.floorMod(shape, INTERVALS.length)];
	}

	private static boolean bit(int mask, int side) {
		return (mask & 1 << side) != 0;
	}

	private static void set(int[] out, int outputs, boolean on) {
		fill(out, outputs, on ? ON : 0);
	}

	private static void fill(int[] out, int outputs, int level) {
		for (int side = 0; side < 4; side++) {
			out[side] = (outputs & 1 << side) != 0 ? level : 0;
		}
	}
}

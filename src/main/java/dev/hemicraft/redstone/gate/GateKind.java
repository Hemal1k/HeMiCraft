package dev.hemicraft.redstone.gate;

/**
 * The Project Red gates. Sides are relative to the gate's rotation: {@link #FRONT} (the usual output), {@link #RIGHT},
 * {@link #BACK} and {@link #LEFT}, as seen from above with the front pointing away. Masks use one bit per side
 * ({@code 1 << side}). The {@code shape} is the gate's configuration (disabled sides, interval, mode), cycled by
 * right-clicking the gate.
 */
public enum GateKind {
	OR("or", "OR", "OR Gate", Shapes.DISABLE_INPUTS),
	NOR("nor", "NOR", "NOR Gate", Shapes.DISABLE_INPUTS),
	NOT("not", "NOT", "NOT Gate", Shapes.DISABLE_OUTPUTS),
	AND("and", "AND", "AND Gate", Shapes.DISABLE_INPUTS),
	NAND("nand", "NND", "NAND Gate", Shapes.DISABLE_INPUTS),
	XOR("xor", "XOR", "XOR Gate", 1),
	XNOR("xnor", "XNR", "XNOR Gate", 1),
	BUFFER("buffer", "BUF", "Buffer Gate", Shapes.DISABLE_OUTPUTS),
	MULTIPLEXER("multiplexer", "MUX", "Multiplexer", 1),
	PULSE("pulse", "PLS", "Pulse Former", 1),
	REPEATER("repeater", "RPT", "Repeater", GateLogic.REPEATER_DELAYS.length),
	RANDOMIZER("randomizer", "RND", "Randomizer", 1),
	RS_LATCH("rs_latch", "RS", "RS Latch", 2),
	TOGGLE_LATCH("toggle_latch", "TGL", "Toggle Latch", 1),
	TRANSPARENT_LATCH("transparent_latch", "TL", "Transparent Latch", 2),
	LIGHT_SENSOR("light_sensor", "LUX", "Light Sensor", 3),
	RAIN_SENSOR("rain_sensor", "RAI", "Rain Sensor", 1),
	TIMER("timer", "TMR", "Timer", GateLogic.INTERVALS.length),
	SEQUENCER("sequencer", "SEQ", "Sequencer", GateLogic.INTERVALS.length),
	COUNTER("counter", "CNT", "Counter", GateLogic.COUNTER_MAX.length),
	STATE_CELL("state_cell", "STC", "State Cell", GateLogic.INTERVALS.length),
	SYNCHRONIZER("synchronizer", "SYN", "Synchronizer", 1),
	COMPARATOR("comparator", "CMP", "Comparator", 2);

	public static final int FRONT = 0;
	public static final int RIGHT = 1;
	public static final int BACK = 2;
	public static final int LEFT = 3;
	public static final int F = 1 << FRONT;
	public static final int R = 1 << RIGHT;
	public static final int B = 1 << BACK;
	public static final int L = 1 << LEFT;

	private final String id;
	private final String label;
	private final String english;
	private final int shapes;

	GateKind(String id, String label, String english, int shapes) {
		this.id = id;
		this.label = label;
		this.english = english;
		this.shapes = shapes;
	}

	/** Item and part id without the {@code _gate} suffix. */
	public String id() {
		return id;
	}

	/** Up to three letters printed on the gate's texture. */
	public String label() {
		return label;
	}

	public String english() {
		return english;
	}

	/** Number of configurations. */
	public int shapes() {
		return shapes;
	}

	/** Default configuration: the timers start at one second, the counter at 10. */
	public int defaultShape() {
		return switch (this) {
			case TIMER, SEQUENCER, STATE_CELL -> GateLogic.DEFAULT_INTERVAL;
			case COUNTER -> GateLogic.DEFAULT_COUNTER;
			default -> 0;
		};
	}

	/** Sides read as inputs in configuration {@code shape}. */
	public int inputs(int shape) {
		return switch (this) {
			case OR, NOR, AND, NAND -> (R | B | L) & ~(shape << 1);
			case NOT, BUFFER, PULSE, REPEATER, RANDOMIZER, TIMER, STATE_CELL -> B;
			case XOR, XNOR, RS_LATCH, TOGGLE_LATCH, COUNTER -> R | L;
			case MULTIPLEXER, SYNCHRONIZER, COMPARATOR -> R | B | L;
			case TRANSPARENT_LATCH -> B | (shape == 0 ? L : R);
			case LIGHT_SENSOR, RAIN_SENSOR, SEQUENCER -> 0;
		};
	}

	/** Sides that output in configuration {@code shape}. */
	public int outputs(int shape) {
		return switch (this) {
			case NOT, BUFFER -> F | ((shape & 1) == 0 ? R : 0) | ((shape & 2) == 0 ? L : 0);
			case RANDOMIZER, TIMER -> F | R | L;
			case RS_LATCH, TOGGLE_LATCH, COUNTER -> F | B;
			case LIGHT_SENSOR, RAIN_SENSOR, SEQUENCER -> F | R | B | L;
			case STATE_CELL -> F | L;
			default -> F;
		};
	}

	/** How configurations combine with disabling sides. */
	private static final class Shapes {
		/** Three bits: right, back, left input off; at least one input stays. */
		static final int DISABLE_INPUTS = 7;
		/** Two bits: right, left output off. */
		static final int DISABLE_OUTPUTS = 4;
	}
}

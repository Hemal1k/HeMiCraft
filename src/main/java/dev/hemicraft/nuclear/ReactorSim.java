package dev.hemicraft.nuclear;

import org.jspecify.annotations.Nullable;

/**
 * One reactor second of IC2's nuclear reactor (ADR-0023), pure logic so it can be unit tested. The grid is
 * {@link #ROWS} rows of up to {@link #MAX_COLUMNS} columns; only the first {@link #columns()} columns take part (3 plus
 * one per reactor chamber). Slot index = row * 9 + column.
 *
 * <p>Order of one second:
 * <ol>
 * <li>Fuel (only while running): each rod in a cell gives {@code 1 + rods / 2} pulses plus one per neighbouring fuel
 * rod or reflector (a reflector takes one point of wear per rod). Every pulse is {@link #EU_PER_PULSE} EU/t; MOX gets
 * up to five times that with a hot hull. Each rod makes {@code 2 p (p + 1)} hU, split evenly between the neighbours
 * that store heat, or put into the hull if there are none.</li>
 * <li>Cooling (also while stopped), slot by slot: exchangers move heat toward equal fill with the hull and their
 * neighbours; vents pull heat from the hull, then vent themselves; component vents cool their neighbours.</li>
 * <li>Anything holding more heat than its capacity melts (the slot is emptied). The reactor melts down when the hull
 * reaches its capacity: {@link #BASE_HULL} plus the platings.</li>
 * </ol>
 */
public final class ReactorSim {
	public static final int ROWS = 6;
	public static final int MAX_COLUMNS = 9;
	public static final int MIN_COLUMNS = 3;
	public static final int SLOTS = ROWS * MAX_COLUMNS;
	public static final int BASE_HULL = 10_000;
	public static final int EU_PER_PULSE = 5;

	private final @Nullable ReactorComponent[] parts = new ReactorComponent[SLOTS];
	private final int[] values = new int[SLOTS];
	private int columns = MIN_COLUMNS;
	private int hullHeat;

	/** Result of one second: EU/t for the next 20 ticks and whether the hull reached its capacity. */
	public record Result(double euPerTick, int heatMade, boolean meltdown) {
	}

	public void set(int slot, @Nullable ReactorComponent part, int value) {
		parts[slot] = part;
		values[slot] = part == null ? 0 : value;
	}

	public @Nullable ReactorComponent part(int slot) {
		return parts[slot];
	}

	/** Heat (vents, exchangers, coolant), seconds used (fuel) or wear (reflectors). */
	public int value(int slot) {
		return values[slot];
	}

	public int columns() {
		return columns;
	}

	public void setColumns(int columns) {
		this.columns = Math.clamp(columns, MIN_COLUMNS, MAX_COLUMNS);
	}

	public int hullHeat() {
		return hullHeat;
	}

	public void setHullHeat(int heat) {
		hullHeat = Math.max(0, heat);
	}

	public static boolean active(int slot, int columns) {
		return slot % MAX_COLUMNS < columns;
	}

	public int maxHullHeat() {
		int max = BASE_HULL;
		for (int slot = 0; slot < SLOTS; slot++) {
			if (parts[slot] != null && active(slot, columns)) {
				max += parts[slot].hullBonus();
			}
		}
		return max;
	}

	/** Explosion power when the reactor melts down: grows with the fuel inside, shrinks with plating. */
	public float explosionPower() {
		int rods = 0;
		double factor = 1.0;
		for (int slot = 0; slot < SLOTS; slot++) {
			ReactorComponent part = parts[slot];
			if (part != null && active(slot, columns)) {
				if (part.kind == ReactorComponent.Kind.FUEL) {
					rods += part.rods;
				}
				factor *= part.explosionFactor();
			}
		}
		return (float) (Math.min(12.0, 4.0 + rods * 0.25) * factor);
	}

	/** Runs one reactor second; {@code running} = a redstone signal reaches the reactor. */
	public Result tick(boolean running) {
		int hullMax = maxHullHeat();
		double eu = 0;
		int heatMade = 0;
		if (running) {
			double moxFactor = 1.0 + 4.0 * Math.min(1.0, (double) hullHeat / hullMax);
			for (int slot = 0; slot < SLOTS; slot++) {
				ReactorComponent part = parts[slot];
				if (part == null || part.kind != ReactorComponent.Kind.FUEL || !active(slot, columns)) {
					continue;
				}
				int accepting = 0;
				int heatTargets = 0;
				for (int neighbour : neighbours(slot)) {
					ReactorComponent other = neighbour < 0 ? null : parts[neighbour];
					if (other == null) {
						continue;
					}
					if (other.acceptsPulses()) {
						accepting++;
						if (other.kind == ReactorComponent.Kind.REFLECTOR) {
							values[neighbour] += part.rods;
						}
					}
					if (other.storesHeat()) {
						heatTargets++;
					}
				}
				int pulses = 1 + part.rods / 2 + accepting;
				eu += part.rods * pulses * EU_PER_PULSE * (part.mox ? moxFactor : 1.0);
				int heat = part.rods * 2 * pulses * (pulses + 1);
				heatMade += heat;
				spreadHeat(slot, heat, heatTargets);
				values[slot]++;
				if (values[slot] >= part.max) {
					set(slot, part.depleted(), 0);
				}
			}
			for (int slot = 0; slot < SLOTS; slot++) {
				ReactorComponent part = parts[slot];
				if (part != null && part.kind == ReactorComponent.Kind.REFLECTOR && part.max > 0 && values[slot] >= part.max) {
					set(slot, null, 0);
				}
			}
		}
		for (int slot = 0; slot < SLOTS; slot++) {
			ReactorComponent part = parts[slot];
			if (part != null && active(slot, columns)) {
				cool(slot, part, hullMax);
			}
		}
		for (int slot = 0; slot < SLOTS; slot++) {
			ReactorComponent part = parts[slot];
			if (part != null && part.storesHeat() && values[slot] > part.max) {
				set(slot, null, 0);
			}
		}
		hullHeat = Math.max(0, hullHeat);
		return new Result(eu, heatMade, hullHeat >= hullMax);
	}

	private void spreadHeat(int slot, int heat, int targets) {
		if (targets == 0) {
			hullHeat += heat;
			return;
		}
		int share = heat / targets;
		int rest = heat - share * targets;
		for (int neighbour : neighbours(slot)) {
			ReactorComponent other = neighbour < 0 ? null : parts[neighbour];
			if (other != null && other.storesHeat()) {
				values[neighbour] += share + rest;
				rest = 0;
			}
		}
	}

	private void cool(int slot, ReactorComponent part, int hullMax) {
		switch (part.kind) {
			case EXCHANGER -> {
				if (part.neighbourExchange() > 0) {
					for (int neighbour : neighbours(slot)) {
						ReactorComponent other = neighbour < 0 ? null : parts[neighbour];
						if (other != null && other.storesHeat()) {
							int move = balance(values[slot], part.max, values[neighbour], other.max, part.neighbourExchange());
							values[slot] -= move;
							values[neighbour] += move;
						}
					}
				}
				if (part.hullExchange() > 0) {
					int move = balance(values[slot], part.max, hullHeat, hullMax, part.hullExchange());
					values[slot] -= move;
					hullHeat += move;
				}
			}
			case VENT -> {
				if (part.hullVent() > 0) {
					int pulled = Math.min(part.hullVent(), hullHeat);
					hullHeat -= pulled;
					values[slot] += pulled;
				}
				values[slot] -= Math.min(part.selfVent(), values[slot]);
				if (part.neighbourVent() > 0) {
					for (int neighbour : neighbours(slot)) {
						ReactorComponent other = neighbour < 0 ? null : parts[neighbour];
						if (other != null && other.storesHeat()) {
							values[neighbour] -= Math.min(part.neighbourVent(), values[neighbour]);
						}
					}
				}
			}
			default -> {
			}
		}
	}

	/**
	 * Heat to move from A to B (negative: from B to A) so both are equally full, limited to {@code rate}.
	 */
	static int balance(int heatA, int capA, int heatB, int capB, int rate) {
		long equal = ((long) heatA * capB - (long) heatB * capA) / ((long) capA + capB);
		return Math.clamp(equal, -rate, rate);
	}

	/** Up, down, left, right inside the active grid; -1 where there is none. */
	private int[] neighbours(int slot) {
		int row = slot / MAX_COLUMNS;
		int column = slot % MAX_COLUMNS;
		return new int[] {
			row > 0 ? slot - MAX_COLUMNS : -1,
			row < ROWS - 1 ? slot + MAX_COLUMNS : -1,
			column > 0 ? slot - 1 : -1,
			column < columns - 1 ? slot + 1 : -1
		};
	}
}

package dev.hemicraft.nuclear;

import org.jspecify.annotations.Nullable;

/**
 * What a reactor slot can hold (ADR-0023), with IC2's numbers. Pure data: the simulation in {@link ReactorSim} reads it
 * and the items only point at it. {@link #max} is the lifetime in reactor seconds (fuel), the durability in absorbed
 * pulses (reflectors, 0 = unbreakable) or the heat capacity in hU (vents, exchangers, coolant cells).
 */
public enum ReactorComponent {
	URANIUM_ROD(Kind.FUEL, 1, 20_000, false),
	DUAL_URANIUM_ROD(Kind.FUEL, 2, 20_000, false),
	QUAD_URANIUM_ROD(Kind.FUEL, 4, 20_000, false),
	MOX_ROD(Kind.FUEL, 1, 10_000, true),
	DUAL_MOX_ROD(Kind.FUEL, 2, 10_000, true),
	QUAD_MOX_ROD(Kind.FUEL, 4, 10_000, true),
	DEPLETED_URANIUM_ROD(Kind.DEPLETED, 1),
	DEPLETED_DUAL_URANIUM_ROD(Kind.DEPLETED, 2),
	DEPLETED_QUAD_URANIUM_ROD(Kind.DEPLETED, 4),
	DEPLETED_MOX_ROD(Kind.DEPLETED, 1),
	DEPLETED_DUAL_MOX_ROD(Kind.DEPLETED, 2),
	DEPLETED_QUAD_MOX_ROD(Kind.DEPLETED, 4),
	NEUTRON_REFLECTOR(Kind.REFLECTOR, 30_000),
	THICK_NEUTRON_REFLECTOR(Kind.REFLECTOR, 120_000),
	IRIDIUM_NEUTRON_REFLECTOR(Kind.REFLECTOR, 0),
	/** Vents: capacity, self vent, pulled from the hull, vented from each neighbour (hU/s). */
	HEAT_VENT(Kind.VENT, 1_000, 6, 0, 0),
	REACTOR_HEAT_VENT(Kind.VENT, 1_000, 5, 5, 0),
	OVERCLOCKED_HEAT_VENT(Kind.VENT, 1_000, 20, 36, 0),
	ADVANCED_HEAT_VENT(Kind.VENT, 1_000, 12, 0, 0),
	COMPONENT_HEAT_VENT(Kind.VENT, 0, 0, 0, 4),
	/** Exchangers: capacity, exchanged with the hull, exchanged with each neighbour (hU/s). */
	HEAT_EXCHANGER(Kind.EXCHANGER, 2_500, 4, 12, 0),
	ADVANCED_HEAT_EXCHANGER(Kind.EXCHANGER, 10_000, 8, 24, 0),
	REACTOR_HEAT_EXCHANGER(Kind.EXCHANGER, 5_000, 72, 0, 0),
	COMPONENT_HEAT_EXCHANGER(Kind.EXCHANGER, 5_000, 0, 36, 0),
	COOLANT_CELL_10K(Kind.COOLANT, 10_000),
	COOLANT_CELL_30K(Kind.COOLANT, 30_000),
	COOLANT_CELL_60K(Kind.COOLANT, 60_000),
	/** Platings: extra hull capacity (hU) and the explosion factor in percent. */
	REACTOR_PLATING(Kind.PLATING, 0, 1_000, 95, 0),
	HEAT_CAPACITY_REACTOR_PLATING(Kind.PLATING, 0, 1_700, 99, 0),
	CONTAINMENT_REACTOR_PLATING(Kind.PLATING, 0, 500, 90, 0);

	public enum Kind {
		FUEL, DEPLETED, REFLECTOR, VENT, EXCHANGER, COOLANT, PLATING
	}

	public final Kind kind;
	/** Fuel rods in one item (1, 2 or 4) for fuel and depleted fuel. */
	public final int rods;
	public final int max;
	public final boolean mox;
	/** Vent: hU/s vented from itself. Exchanger: hU/s exchanged with the hull. Plating: extra hull capacity. */
	private final int a;
	/** Vent: hU/s pulled from the hull. Exchanger: hU/s exchanged with each neighbour. Plating: explosion percent. */
	private final int b;
	/** Vent: hU/s vented from each heat-storing neighbour. */
	private final int c;

	ReactorComponent(Kind kind, int rods, int max, boolean mox) {
		this.kind = kind;
		this.rods = rods;
		this.max = max;
		this.mox = mox;
		this.a = 0;
		this.b = 0;
		this.c = 0;
	}

	/** Depleted fuel ({@code value} = rods) or a reflector / coolant cell ({@code value} = max). */
	ReactorComponent(Kind kind, int value) {
		this.kind = kind;
		this.rods = kind == Kind.DEPLETED ? value : 0;
		this.max = kind == Kind.DEPLETED ? 0 : value;
		this.mox = false;
		this.a = 0;
		this.b = 0;
		this.c = 0;
	}

	ReactorComponent(Kind kind, int max, int a, int b, int c) {
		this.kind = kind;
		this.rods = 0;
		this.max = max;
		this.mox = false;
		this.a = a;
		this.b = b;
		this.c = c;
	}

	/** Holds heat in its own buffer (fuel heat goes there before the hull). */
	public boolean storesHeat() {
		return (kind == Kind.VENT || kind == Kind.EXCHANGER || kind == Kind.COOLANT) && max > 0;
	}

	/** Takes part in fuel pulses: fuel rods and reflectors. */
	public boolean acceptsPulses() {
		return kind == Kind.FUEL || kind == Kind.REFLECTOR;
	}

	public int selfVent() {
		return kind == Kind.VENT ? a : 0;
	}

	public int hullVent() {
		return kind == Kind.VENT ? b : 0;
	}

	public int neighbourVent() {
		return kind == Kind.VENT ? c : 0;
	}

	public int hullExchange() {
		return kind == Kind.EXCHANGER ? a : 0;
	}

	public int neighbourExchange() {
		return kind == Kind.EXCHANGER ? b : 0;
	}

	public int hullBonus() {
		return kind == Kind.PLATING ? a : 0;
	}

	public double explosionFactor() {
		return kind == Kind.PLATING ? b / 100.0 : 1.0;
	}

	/** Whether the item wears out (fuel lifetime, reflector durability or heat capacity shown as a damage bar). */
	public boolean hasBar() {
		return max > 0;
	}

	/** What a spent fuel rod turns into. */
	public @Nullable ReactorComponent depleted() {
		return switch (this) {
			case URANIUM_ROD -> DEPLETED_URANIUM_ROD;
			case DUAL_URANIUM_ROD -> DEPLETED_DUAL_URANIUM_ROD;
			case QUAD_URANIUM_ROD -> DEPLETED_QUAD_URANIUM_ROD;
			case MOX_ROD -> DEPLETED_MOX_ROD;
			case DUAL_MOX_ROD -> DEPLETED_DUAL_MOX_ROD;
			case QUAD_MOX_ROD -> DEPLETED_QUAD_MOX_ROD;
			default -> null;
		};
	}
}

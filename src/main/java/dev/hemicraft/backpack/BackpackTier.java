package dev.hemicraft.backpack;

import dev.hemicraft.api.energy.EnergyTier;

/** The three backpacks (ADR-0038). */
public enum BackpackTier {
	FIELD("field_backpack", "Field Backpack", EnergyTier.LV, 30_000, 3, 2),
	ENGINEER("engineers_backpack", "Engineer's Backpack", EnergyTier.MV, 200_000, 5, 3),
	CARBON("carbon_backpack", "Carbon Backpack", EnergyTier.HV, 1_500_000, 6, 4);

	/** Module slots a backpack of the highest tier has; every tier keeps room for them, so an upgrade moves no items. */
	public static final int MAX_MODULES = 4;

	public final String id;
	final String names;
	final EnergyTier energy;
	final long capacity;
	public final int rows;
	public final int modules;

	BackpackTier(String id, String names, EnergyTier energy, long capacity, int rows, int modules) {
		this.id = id;
		this.names = names;
		this.energy = energy;
		this.capacity = capacity;
		this.rows = rows;
		this.modules = modules;
	}

	public int slots() {
		return rows * 9;
	}
}

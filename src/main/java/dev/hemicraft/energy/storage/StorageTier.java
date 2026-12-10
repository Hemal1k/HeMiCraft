package dev.hemicraft.energy.storage;

import dev.hemicraft.api.energy.EnergyTier;

/** Energy storage blocks (IC2 numbers, docs/design/energy.md §6). */
public enum StorageTier {
	BATBOX("batbox", "BatBox", EnergyTier.LV, 40_000),
	CESU("cesu", "CESU", EnergyTier.MV, 300_000),
	MFE("mfe", "MFE", EnergyTier.HV, 4_000_000),
	MFSU("mfsu", "MFSU", EnergyTier.EV, 40_000_000);

	private final String id;
	private final String names;
	private final EnergyTier tier;
	private final long capacity;

	StorageTier(String id, String names, EnergyTier tier, long capacity) {
		this.id = id;
		this.names = names;
		this.tier = tier;
		this.capacity = capacity;
	}

	public String id() {
		return id;
	}

	public String names() {
		return names;
	}

	public EnergyTier tier() {
		return tier;
	}

	public long capacity() {
		return capacity;
	}
}

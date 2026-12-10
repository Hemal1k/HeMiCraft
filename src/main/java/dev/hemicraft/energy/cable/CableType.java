package dev.hemicraft.energy.cable;


/**
 * Cable kinds (docs/design/energy.md §3). Loss is per packet per block in milli-EU. One insulated variant per metal
 * (content-list simplification); uninsulated cables are cheaper but lose more.
 */
public enum CableType {
	TIN("tin_cable", "Tin Cable", 200, 32, 4),
	COPPER("copper_cable", "Copper Cable", 300, 128, 4),
	INSULATED_COPPER("insulated_copper_cable", "Insulated Copper Cable", 200, 128, 6),
	GOLD("gold_cable", "Gold Cable", 500, 512, 4),
	INSULATED_GOLD("insulated_gold_cable", "Insulated Gold Cable", 400, 512, 6),
	HV("hv_cable", "HV Cable", 1000, 2048, 4),
	INSULATED_HV("insulated_hv_cable", "Insulated HV Cable", 800, 2048, 6),
	GLASS_FIBRE("glass_fibre_cable", "Glass Fibre Cable", 25, 8192, 4);

	private final String id;
	private final String names;
	private final long lossMilli;
	private final long capacity;
	private final int thickness;

	CableType(String id, String names, long lossMilli, long capacity, int thickness) {
		this.id = id;
		this.names = names;
		this.lossMilli = lossMilli;
		this.capacity = capacity;
		this.thickness = thickness;
	}

	public String id() {
		return id;
	}

	public String names() {
		return names;
	}

	public long lossMilli() {
		return lossMilli;
	}

	public long capacity() {
		return capacity;
	}

	/** Insulated cables and glass fibre can carry a control core (ADR-0066). */
	public boolean canHaveCore() {
		return this == INSULATED_COPPER || this == INSULATED_GOLD || this == INSULATED_HV || this == GLASS_FIBRE;
	}

	/** Width in pixels (4 = bare, 6 = insulated). */
	public int thickness() {
		return thickness;
	}
}

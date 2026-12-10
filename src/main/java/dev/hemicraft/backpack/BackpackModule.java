package dev.hemicraft.backpack;


/** What can be built into a backpack (ADR-0038). Modules run on the backpack's charge. */
public enum BackpackModule {
	MAGNET("magnet", "Magnet Module",
		"Pulls in items nearby; not while sneaking"),
	CHARGING("charging", "Charging Module",
		"Charges electric tools and armour you carry"),
	COMPACTING("compacting", "Compacting Module",
		"Presses nine into one where that can be undone"),
	FEEDING("feeding", "Feeding Module",
		"Feeds you from the backpack; tin cans are ideal"),
	SORTING("sorting", "Sorting Module",
		"Packs items the backpack already holds (not from the hotbar)");

	public final String id;
	final String names;
	private final String tooltip;

	BackpackModule(String id, String names, String tooltip) {
		this.id = id;
		this.names = names;
		this.tooltip = tooltip;
	}

	public String tooltipKey() {
		return "tooltip.hemicraft.backpack_module." + id;
	}

	public String tooltip() {
		return tooltip;
	}
}

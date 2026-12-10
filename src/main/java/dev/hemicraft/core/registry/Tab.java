package dev.hemicraft.core.registry;

import java.util.Locale;

/** Logical creative tabs (brief §5.4). */
public enum Tab {
	MATERIALS("HeMiCraft: Materials"),
	ENERGY("HeMiCraft: Energy"),
	MACHINES("HeMiCraft: Machines"),
	LOGISTICS("HeMiCraft: Logistics"),
	REDSTONE("HeMiCraft: Redstone"),
	TOOLS("HeMiCraft: Tools");

	private final String names;

	Tab(String names) {
		this.names = names;
	}

	public String names() {
		return names;
	}

	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}
}

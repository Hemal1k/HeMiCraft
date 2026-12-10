package dev.hemicraft.machine;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Screen layout of a machine, shared by server and client so both build the same slots. The client screen draws
 * everything procedurally from this description (no GUI textures needed).
 *
 * @param slots    machine slots, in container order
 * @param energy   top-left corner of the vertical energy bar, or null
 * @param progress top-left corner of the progress arrow, or null
 * @param fuel     top-left corner of the burn flame, or null
 * @param info     how to print the {@link MachineData#RATE} value
 * @param redstone top-left corner of the redstone mode button, or null
 */
public record MachineLayout(List<SlotSpec> slots, @Nullable Point energy, @Nullable Point progress, @Nullable Point fuel, Info info,
		@Nullable Point redstone) {
	public MachineLayout(List<SlotSpec> slots, @Nullable Point energy, @Nullable Point progress, @Nullable Point fuel, Info info) {
		this(slots, energy, progress, fuel, info, null);
	}

	public enum Info {
		NONE,
		/** Tenths of EU/t currently generated. */
		GENERATION,
		/** Transformer mode: 0 = step down, 1 = step up. */
		TRANSFORMER,
		/** Processing machine: energy use in EU/t. */
		CONSUMPTION,
		/** Engine: tenths of EU/t generated and the heat in {@link MachineData#MODE}. */
		ENGINE,
		/** Nuclear reactor: EU/t in RATE, hull heat 0–1000 in PROGRESS, active grid columns in MODE. */
		REACTOR,
		/** Filler: EU/t in RATE, run progress in PROGRESS, pattern in MODE (cycled by the button). */
		FILLER
	}

	public enum SlotKind {
		/** Any item the machine accepts. */
		INPUT,
		/** Results; nothing can be placed. */
		OUTPUT,
		/** Energy item to charge from the machine. */
		CHARGE,
		/** Energy item to drain into the machine. */
		DISCHARGE,
		/** Burnable fuel. */
		FUEL,
		/** Machine upgrade (overclocker, transformer, energy storage, ejector, pulling). */
		UPGRADE
	}

	public record SlotSpec(int x, int y, SlotKind kind) {
	}

	public record Point(int x, int y) {
	}

	/** Machines that give items back have settings for their sides. */
	public boolean sides() {
		return slots.stream().anyMatch(slot -> slot.kind() == SlotKind.OUTPUT);
	}

	public int size() {
		return slots.size();
	}

	/** Top of the player inventory: the standard 84, or below the machine slots when they reach further down. */
	public int inventoryY() {
		int bottom = slots.stream().mapToInt(SlotSpec::y).max().orElse(0) + 18;
		return bottom > 76 ? bottom + 32 : 84;
	}

	/** The four upgrade slots right of the work area, where every machine has them (ADR-0064). */
	public static final List<SlotSpec> UPGRADES = List.of(slot(134, 26, SlotKind.UPGRADE), slot(152, 26, SlotKind.UPGRADE),
		slot(134, 44, SlotKind.UPGRADE), slot(152, 44, SlotKind.UPGRADE));
	/** Where the redstone or mode button sits when the upgrades are there. */
	public static final Point BUTTON = at(153, 63);

	/** {@code slots} followed by the four upgrade slots. */
	@SafeVarargs
	public static List<SlotSpec> withUpgrades(SlotSpec... slots) {
		List<SlotSpec> all = new java.util.ArrayList<>(List.of(slots));
		all.addAll(UPGRADES);
		return List.copyOf(all);
	}

	public static SlotSpec slot(int x, int y, SlotKind kind) {
		return new SlotSpec(x, y, kind);
	}

	public static Point at(int x, int y) {
		return new Point(x, y);
	}
}

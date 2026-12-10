package dev.hemicraft.machine;

import java.util.Locale;
import net.minecraft.network.chat.Component;

/** Translation keys of machine screens shared by server-side code and the client. */
public final class MachineText {
	public static final String REDSTONE_MODE = "gui.hemicraft.redstone_mode";
	public static final String HEAT = "gui.hemicraft.heat";
	public static final String FILLER_PATTERN = "gui.hemicraft.filler.pattern";
	/** Recipe viewer texts: "%s EU in %s s" and "%s%% chance". */
	public static final String RECIPE_ENERGY = "gui.hemicraft.recipe_energy";
	public static final String CHANCE = "gui.hemicraft.chance";

	private MachineText() {
	}

	/** Title of a machine recipe category in JEI/REI, e.g. {@code recipe_category.hemicraft.macerating}. */
	public static String categoryKey(String id) {
		return "recipe_category.hemicraft." + id;
	}

	public static String redstoneModeKey(ProcessingMachineBlockEntity.RedstoneMode mode) {
		return REDSTONE_MODE + "." + mode.name().toLowerCase(Locale.ROOT);
	}

	public static Component fillerPattern(int ordinal) {
		return Component.translatable(FILLER_PATTERN,
			Component.translatable(dev.hemicraft.logistics.quarry.FillerPattern.of(ordinal).key()));
	}

	public static Component redstoneMode(int ordinal) {
		ProcessingMachineBlockEntity.RedstoneMode[] modes = ProcessingMachineBlockEntity.RedstoneMode.values();
		ProcessingMachineBlockEntity.RedstoneMode mode = modes[Math.clamp(ordinal, 0, modes.length - 1)];
		return Component.translatable(REDSTONE_MODE, Component.translatable(redstoneModeKey(mode)));
	}
}

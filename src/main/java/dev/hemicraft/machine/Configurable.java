package dev.hemicraft.machine;

import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** A block whose settings a {@link SettingsCardItem} can carry to others. */
public interface Configurable {
	/** Settings only go to blocks of the same kind. */
	String settingsKind();

	void saveSettings(ValueOutput output);

	/** Settings this block does not have are ignored, missing ones stay as they are. */
	void loadSettings(ValueInput input);
}

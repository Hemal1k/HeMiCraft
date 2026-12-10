package dev.hemicraft.client.compat.modmenu;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import dev.hemicraft.client.settings.SettingsScreen;

/** The settings button in Mod Menu; only loaded when Mod Menu is installed. */
public final class HCModMenu implements ModMenuApi {
	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return SettingsScreen::new;
	}
}

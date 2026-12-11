package dev.hemicraft.gametest;

import dev.hemicraft.client.ClientConfig;
import dev.hemicraft.client.settings.ModSettings;
import dev.hemicraft.client.settings.SettingsScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;

/** The settings screen: every switch has a text and works; Mod Menu finds it. */
public final class SettingsClientGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		for (ModSettings.Section section : ModSettings.SECTIONS) {
			for (ModSettings.Switch option : section.switches()) {
				boolean before = option.get().getAsBoolean();
				option.set().accept(!before);
				boolean changed = option.get().getAsBoolean() != before;
				option.set().accept(before);
				if (!changed || !Language.getInstance().has(option.key()) || !Language.getInstance().has(option.aboutKey())) {
					throw new AssertionError("setting " + option.id());
				}
			}
		}
		boolean rotate = ClientConfig.get().map.rotate;
		context.setScreen(() -> new SettingsScreen(new TitleScreen(false)));
		context.waitTicks(10);
		SetupClientGameTest.shot(context, "settings");
		context.runOnClient(client -> client.gui.screen().children().forEach(child -> press(child, "option.hemicraft.minimap_rotate")));
		context.waitTick();
		if (ClientConfig.get().map.rotate == rotate) {
			throw new AssertionError("the button does not change the setting");
		}
		ClientConfig.get().map.rotate = rotate;
		context.setScreen(() -> new TitleScreen(false));
		if (FabricLoader.getInstance().isModLoaded("modmenu")) {
			Object entry = FabricLoader.getInstance().getEntrypointContainers("modmenu", Object.class).stream()
				.filter(container -> container.getProvider().getMetadata().getId().equals("hemicraft")).findFirst().orElseThrow().getEntrypoint();
			System.out.println("Mod Menu: " + entry);
		}
	}

	private static void press(Object widget, String key) {
		if (widget instanceof ContainerEventHandler parent) {
			parent.children().forEach(child -> press(child, key));
		} else if (widget instanceof CycleButton<?> button && button.getMessage().getString().startsWith(Component.translatable(key).getString())) {
			button.onPress(new KeyEvent(257, 0, 0, false));
		}
	}
}

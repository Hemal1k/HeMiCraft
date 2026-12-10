package dev.hemicraft.client.settings;

import com.mojang.serialization.Codec;
import dev.hemicraft.client.ClientConfig;
import dev.hemicraft.client.map.MapSettings;
import dev.hemicraft.core.config.CommonConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.Component;

/**
 * Every setting of the mod, opened from the manual and from Mod Menu (ADR-0050). Those of {@code common.json} belong to
 * the owner of the server and cannot be changed while playing on one.
 */
public final class SettingsScreen extends OptionsSubScreen {
	private static final int SIZE_STEP = 8;

	private final boolean texturesBefore = ClientConfig.get().regenerateTextures;

	public SettingsScreen(Screen lastScreen) {
		super(lastScreen, Minecraft.getInstance().options, Component.translatable(ModSettings.TITLE));
	}

	@Override
	protected void addOptions() {
		boolean guest = minecraft.level != null && !minecraft.hasSingleplayerServer();
		for (ModSettings.Section section : ModSettings.SECTIONS) {
			list.addHeader(Component.translatable(section.key()));
			List<OptionInstance<?>> options = new ArrayList<>();
			for (ModSettings.Switch option : section.switches()) {
				options.add(OptionInstance.createBoolean(option.key(), OptionInstance.cachedConstantTooltip(Component.translatable(option.aboutKey())),
					option.get().getAsBoolean(), option.set()::accept));
			}
			if (section.id().equals("map")) {
				options.add(size());
				options.add(zoom());
			} else if (section.id().equals("play")) {
				options.add(overvoltage());
				options.add(explosionPower());
			}
			list.addSmall(options.toArray(OptionInstance[]::new));
			if (guest && section.server()) {
				for (OptionInstance<?> option : options) {
					AbstractWidget widget = list.findOption(option);
					if (widget != null) {
						widget.active = false;
					}
				}
			}
		}
	}

	private static OptionInstance<Integer> size() {
		MapSettings map = ClientConfig.get().map;
		return new OptionInstance<>(ModSettings.SIZE, OptionInstance.noTooltip(),
			(caption, value) -> Options.genericValueLabel(caption, Component.translatable(ModSettings.PIXELS, value * SIZE_STEP)),
			new OptionInstance.IntRange(6, 30), Math.clamp(map.size / SIZE_STEP, 6, 30), value -> map.size = value * SIZE_STEP);
	}

	private static OptionInstance<Integer> zoom() {
		MapSettings map = ClientConfig.get().map;
		return new OptionInstance<>(ModSettings.ZOOM, OptionInstance.noTooltip(),
			(caption, value) -> Options.genericValueLabel(caption, Component.literal(value == -2 ? "0.25x" : value < 0 ? "0.5x" : (1 << value) + "x")),
			new OptionInstance.IntRange(-2, 2), Math.clamp(Math.getExponent(map.zoom), -2, 2), value -> map.zoom = Math.scalb(1.0, value));
	}

	private static OptionInstance<CommonConfig.Overvoltage> overvoltage() {
		CommonConfig.Energy energy = CommonConfig.get().energy;
		List<CommonConfig.Overvoltage> values = List.of(CommonConfig.Overvoltage.values());
		return new OptionInstance<>(ModSettings.OVERVOLTAGE, OptionInstance.cachedConstantTooltip(Component.translatable(ModSettings.OVERVOLTAGE + ".about")),
			(caption, value) -> Component.translatable(ModSettings.OVERVOLTAGE + "." + value.name().toLowerCase(Locale.ROOT)),
			new OptionInstance.Enum<>(values, Codec.INT.xmap(values::get, Enum::ordinal)), energy.overvoltage, value -> energy.overvoltage = value);
	}

	private static OptionInstance<Integer> explosionPower() {
		CommonConfig.Energy energy = CommonConfig.get().energy;
		return new OptionInstance<>(ModSettings.POWER, OptionInstance.cachedConstantTooltip(Component.translatable(ModSettings.POWER + ".about")),
			(caption, value) -> Options.genericValueLabel(caption, Component.literal(String.valueOf(value / 2.0))),
			new OptionInstance.IntRange(0, 8), Math.clamp(Math.round(energy.explosionPower * 2), 0, 8), value -> energy.explosionPower = value / 2.0F);
	}

	@Override
	public void removed() {
		super.removed();
		ClientConfig.get().save();
		CommonConfig.get().save();
	}

	@Override
	public void onClose() {
		super.onClose();
		if (ClientConfig.get().regenerateTextures != texturesBefore) {
			minecraft.reloadResourcePacks();
		}
	}
}

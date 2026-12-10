package dev.hemicraft.energy;

import dev.hemicraft.HeMiCraft;
import dev.hemicraft.api.energy.EnergyTier;
import java.text.NumberFormat;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** Shared texts for energy amounts (tooltips, screens, Jade). */
public final class EnergyText {
	public static final String STORED = "tooltip." + HeMiCraft.MOD_ID + ".energy.stored";
	public static final String STORED_OF = "tooltip." + HeMiCraft.MOD_ID + ".energy.stored_of";
	public static final String TIER = "tooltip." + HeMiCraft.MOD_ID + ".energy.tier";
	public static final String RATE = "tooltip." + HeMiCraft.MOD_ID + ".energy.rate";
	public static final String HEAT = "tooltip." + HeMiCraft.MOD_ID + ".engine.heat";
	public static final String STEP_UP = "tooltip." + HeMiCraft.MOD_ID + ".transformer.step_up";
	public static final String STEP_DOWN = "tooltip." + HeMiCraft.MOD_ID + ".transformer.step_down";

	private EnergyText() {
	}

	/** Thousands separated with a plain space, the same in every language. */
	public static String number(long value) {
		return NumberFormat.getIntegerInstance(Locale.ROOT).format(value).replace(',', ' ');
	}

	public static Component stored(long stored) {
		return Component.translatable(STORED, number(stored)).withStyle(ChatFormatting.GRAY);
	}

	public static Component storedOf(long stored, long capacity) {
		return Component.translatable(STORED_OF, number(stored), number(capacity)).withStyle(ChatFormatting.GRAY);
	}

	public static Component tier(EnergyTier tier) {
		return Component.translatable(TIER, tier.name(), tier.packet()).withStyle(ChatFormatting.DARK_GRAY);
	}

	/** {@code tenths} = tenths of EU/t. */
	public static Component rate(int tenths) {
		return Component.translatable(RATE, tenths / 10 + "." + tenths % 10);
	}
}

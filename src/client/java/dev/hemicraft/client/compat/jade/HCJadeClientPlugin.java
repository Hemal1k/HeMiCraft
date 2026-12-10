package dev.hemicraft.client.compat.jade;

import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.compat.jade.HCJadePlugin;
import dev.hemicraft.energy.EnergyText;
import dev.hemicraft.machine.MachineBlock;
import dev.hemicraft.machine.MachineLayout;
import dev.hemicraft.machine.MachineText;
import net.minecraft.nbt.CompoundTag;
import dev.hemicraft.client.screen.MachineScreen;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.config.IPluginConfig;

/**
 * Jade integration, client side: shows the data {@link HCJadePlugin} sends for machines. Jade instantiates every
 * {@code jade} entrypoint on both sides, so this is not an entrypoint; the client initializer hands it to
 * {@link HCJadePlugin#clientRegistration} instead, keeping client classes off dedicated servers.
 */
public final class HCJadeClientPlugin {
	private HCJadeClientPlugin() {
	}

	/** Installs the client half; only called when Jade is loaded. */
	public static void install() {
		HCJadePlugin.clientRegistration = HCJadeClientPlugin::registerClient;
	}

	private static void registerClient(IWailaClientRegistration registration) {
		registration.registerBlockComponent(MachineTooltip.INSTANCE, MachineBlock.class);
	}

	private enum MachineTooltip implements IBlockComponentProvider {
		INSTANCE;

		@Override
		public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
			CompoundTag data = accessor.getServerData();
			if (!data.contains("tier")) {
				return;
			}
			EnergyTier[] tiers = EnergyTier.values();
			tooltip.add(EnergyText.tier(tiers[Math.clamp(data.getIntOr("tier", 0), 0, tiers.length - 1)]));
			if (data.getBooleanOr("overvoltage", false)) {
				tooltip.add(Component.translatable(MachineScreen.OVERVOLTAGE).withStyle(ChatFormatting.RED));
			}
			int rate = data.getIntOr("rate", 0);
			MachineLayout.Info[] infos = MachineLayout.Info.values();
			switch (infos[Math.clamp(data.getIntOr("info", 0), 0, infos.length - 1)]) {
				case GENERATION, ENGINE, CONSUMPTION, REACTOR -> tooltip.add(EnergyText.rate(rate));
				case TRANSFORMER -> tooltip.add(Component.translatable(rate == 1 ? EnergyText.STEP_UP : EnergyText.STEP_DOWN));
				case NONE -> {
				}
			}
			if (data.contains("engine_heat")) {
				tooltip.add(Component.translatable(EnergyText.HEAT, data.getIntOr("engine_heat", 0)));
			}
			if (data.contains("heat")) {
				tooltip.add(Component.translatable(MachineText.HEAT, data.getIntOr("heat", 0) / 100));
			}
		}

		@Override
		public Identifier getUid() {
			return HCJadePlugin.MACHINE;
		}
	}
}

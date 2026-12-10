package dev.hemicraft;

import dev.hemicraft.core.config.CommonConfig;
import dev.hemicraft.core.item.CoreItems;
import dev.hemicraft.core.registry.CreativeTabs;
import dev.hemicraft.energy.EnergyContent;
import dev.hemicraft.logistics.LogisticsContent;
import dev.hemicraft.materials.Materials;
import dev.hemicraft.processing.ProcessingContent;
import dev.hemicraft.worldgen.HCBiomeModifications;
import dev.hemicraft.worldgen.HCFeatures;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Common (client + dedicated server) entrypoint. */
public final class HeMiCraft implements ModInitializer {
	public static final String MOD_ID = "hemicraft";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		LOGGER.info("HeMiCraft initializing");
		CommonConfig.load(FabricLoader.getInstance().getConfigDir());
		dev.hemicraft.core.Protection.init();
		Materials.init();
		CoreItems.init();
		EnergyContent.init();
		ProcessingContent.init();
		LogisticsContent.init();
		dev.hemicraft.redstone.RedstoneContent.init();
		dev.hemicraft.automation.AutomationContent.init();
		dev.hemicraft.tools.ToolsContent.init();
		dev.hemicraft.backpack.BackpackContent.init();
		dev.hemicraft.core.MapTeleport.init();
		dev.hemicraft.matter.MatterContent.init();
		dev.hemicraft.processing.plant.PlantContent.init();
		dev.hemicraft.logistics.terminal.TerminalContent.init();
		dev.hemicraft.nuclear.NuclearContent.init();
		dev.hemicraft.teleport.TeleportContent.init();
		dev.hemicraft.guide.GuideContent.init();
		dev.hemicraft.worldgen.RuinContent.init();
		dev.hemicraft.worldgen.VanillaLoot.init();
		dev.hemicraft.village.Engineer.init();
		CreativeTabs.init();
		HCFeatures.init();
		HCBiomeModifications.init();
		if (CommonConfig.get().worldgen.classicCaves) {
			// a data pack of its own, so a world can also switch it off
			ResourceLoader.registerBuiltinPack(id("classic_caves"), FabricLoader.getInstance().getModContainer(MOD_ID).orElseThrow(),
				Component.translatable("pack.hemicraft.classic_caves"), PackActivationType.DEFAULT_ENABLED);
		}
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}

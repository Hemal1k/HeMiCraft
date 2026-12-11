package dev.hemicraft.client;

import dev.hemicraft.logistics.terminal.TerminalPackets;
import dev.hemicraft.logistics.terminal.TerminalContent;
import dev.hemicraft.logistics.terminal.TerminalMenu;
import dev.hemicraft.energy.EnergyContent;
import dev.hemicraft.energy.monitor.EnergyReading;
import dev.hemicraft.energy.monitor.EnergyMonitorMenu;
import dev.hemicraft.client.compat.jade.HCJadeClientPlugin;
import net.fabricmc.loader.api.FabricLoader;
import dev.hemicraft.client.screen.MachineScreen;
import dev.hemicraft.client.render.BulkCrateRenderer;
import dev.hemicraft.client.render.FluidPipeRenderer;
import dev.hemicraft.client.render.PipeItemRenderer;
import dev.hemicraft.client.render.TankRenderer;
import dev.hemicraft.logistics.LogisticsContent;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import dev.hemicraft.energy.EnergyText;
import dev.hemicraft.energy.item.EnergyBlockItem;
import dev.hemicraft.machine.MachineMenu;
import dev.hemicraft.machine.Machines;
import dev.hemicraft.machine.UpgradeItem;
import net.minecraft.world.inventory.MenuType;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.client.gui.screens.MenuScreens;
import team.reborn.energy.api.EnergyStorage;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.core.WritableRegistry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;

/** Client-only entrypoint: rendering, screens, client networking handlers. */
public final class HeMiCraftClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		// rubber leaves take the colour of the biome like the game's trees
		net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry.register(
			java.util.List.of(net.minecraft.client.color.block.BlockTintSources.foliage()), dev.hemicraft.materials.Materials.RUBBER_LEAVES);
		dev.hemicraft.client.map.ClientMap.init();
		dev.hemicraft.client.sound.MachineSounds.init();
		dev.hemicraft.guide.GuideItem.setOpener(() -> net.minecraft.client.Minecraft.getInstance().gui
			.setScreen(new dev.hemicraft.client.guide.GuideScreen()));
		net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin.register(context -> context.registerBlockStateResolver(
			dev.hemicraft.redstone.RedstoneContent.PART_HOST, resolver -> {
				dev.hemicraft.client.render.PartHostModel.Unbaked model = new dev.hemicraft.client.render.PartHostModel.Unbaked();
				resolver.block().getStateDefinition().getPossibleStates().forEach(state -> resolver.setModel(state, model));
			}));
		registerFluid(dev.hemicraft.logistics.oil.OilContent.OIL, "oil");
		registerFluid(dev.hemicraft.logistics.oil.OilContent.FUEL, "fuel");
		// Every machine menu uses the generic machine screen (the quarry, mining well and auto crafter were missed once).
		for (MenuType<MachineMenu> menu : Machines.menus()) {
			screen(menu, MachineScreen::new);
		}
		screen(dev.hemicraft.logistics.pipe.FilterMenu.SORTING, dev.hemicraft.client.screen.FilterScreen::new);
		screen(dev.hemicraft.logistics.pipe.FilterMenu.PLAIN, dev.hemicraft.client.screen.FilterScreen::new);
		screen(dev.hemicraft.redstone.RedstoneContent.PROJECT_BENCH_MENU, dev.hemicraft.client.screen.ProjectBenchScreen::new);
		screen(TerminalContent.TERMINAL_MENU, dev.hemicraft.client.screen.TerminalScreen::new);
		ClientPlayNetworking.registerGlobalReceiver(TerminalPackets.Contents.TYPE, (contents, context) -> {
			if (context.player().containerMenu instanceof TerminalMenu menu && menu.containerId == contents.menu()) {
				menu.receive(contents);
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(TerminalPackets.Craftable.TYPE, (craftable, context) -> {
			if (context.player().containerMenu instanceof TerminalMenu menu && menu.containerId == craftable.menu()) {
				menu.receive(craftable);
			}
		});
		screen(EnergyContent.ENERGY_MONITOR_MENU, dev.hemicraft.client.screen.EnergyMonitorScreen::new);
		ClientPlayNetworking.registerGlobalReceiver(EnergyReading.TYPE, (reading, context) -> {
			if (context.player().containerMenu instanceof EnergyMonitorMenu menu && menu.containerId == reading.menu()) {
				menu.reading = reading;
			}
		});
		for (MenuType<dev.hemicraft.backpack.BackpackMenu> menu : dev.hemicraft.backpack.BackpackContent.MENUS.values()) {
			screen(menu, dev.hemicraft.client.screen.BackpackScreen::new);
		}
		KeyMapping backpackKey = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.hemicraft.backpack", com.mojang.blaze3d.platform.InputConstants.KEY_B, KeyMapping.Category.INVENTORY));
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (backpackKey.consumeClick()) {
				if (client.player != null) {
					ClientPlayNetworking.send(new dev.hemicraft.backpack.OpenBackpackPayload());
				}
			}
		});
		renderer(LogisticsContent.ITEM_PIPE, PipeItemRenderer::new);
		renderer(LogisticsContent.FLUID_PIPE, FluidPipeRenderer::new);
		renderer(LogisticsContent.TANK_ENTITY, TankRenderer::new);
		renderer(LogisticsContent.BULK_CRATE_ENTITY, BulkCrateRenderer::new);
		renderer(LogisticsContent.QUARRY.type(), dev.hemicraft.client.render.QuarryRenderer::new);
		if (FabricLoader.getInstance().isModLoaded("jade")) {
			HCJadeClientPlugin.install();
		}

		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(client -> {
			net.minecraft.client.player.LocalPlayer player = client.player;
			if (player != null && dev.hemicraft.tools.JetpackItem.thrusting(player, player.input.keyPresses.jump())) {
				player.setDeltaMovement(dev.hemicraft.tools.JetpackItem.lift(player.getDeltaMovement()));
				player.resetFallDistance();
			}
		});
		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
			int at = Math.min(1, lines.size());
			if (stack.getItem() instanceof dev.hemicraft.energy.item.ElectricItem electric) {
				lines.add(at, EnergyText.tier(electric.tier()));
				lines.add(at, EnergyText.storedOf(electric.getStoredEnergy(stack), electric.capacity()));
			} else if (stack.getItem() instanceof dev.hemicraft.backpack.BackpackModuleItem module) {
				lines.add(at, Component.translatable(module.module().tooltipKey()).withStyle(ChatFormatting.GRAY));
			} else if (stack.getItem() instanceof UpgradeItem upgrade) {
				lines.add(at, Component.translatable(UpgradeItem.tooltipKey(upgrade.type())).withStyle(ChatFormatting.GRAY));
			} else if (stack.is(dev.hemicraft.logistics.LogisticsContent.REDSTONE_ENGINE.block().asItem())) {
				lines.add(at, Component.translatable(dev.hemicraft.core.item.LegacyItem.TOOLTIP,
					Component.translatable("block.hemicraft.generator")).withStyle(ChatFormatting.GRAY));
			} else if (stack.getItem() instanceof net.minecraft.world.item.BlockItem block && block.getBlock() instanceof dev.hemicraft.redstone.lamp.LampBlock lamp
					&& lamp.inverted()) {
				lines.add(at, Component.translatable(dev.hemicraft.redstone.lamp.LampBlock.LEGACY).withStyle(ChatFormatting.GRAY));
			} else if (stack.getItem() instanceof EnergyBlockItem item) {
				lines.add(at, EnergyText.storedOf(stack.getOrDefault(EnergyStorage.ENERGY_COMPONENT, 0L), item.capacity()));
			}
		});
	}

	/**
	 * Registers the screen of a menu (screens are a client registry since 26.4; Fabric keeps it open during init). The
	 * factory is wrapped because a registry takes each value once and several menus share one screen.
	 */
	private static <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void screen(MenuType<? extends M> type,
		MenuScreens.ScreenConstructor<M, U> factory) {
		MenuScreens.ScreenConstructor<M, U> own = factory::create;
		MenuScreens.register((WritableRegistry<MenuScreens.ScreenConstructor<?, ?>>) BuiltInClientRegistries.MENU_SCREEN, type, own);
	}

	/** Registers a block entity renderer (a client registry since 26.4). */
	private static <T extends BlockEntity, S extends BlockEntityRenderState> void renderer(BlockEntityType<? extends T> type,
		BlockEntityRendererProvider<T, S> provider) {
		BlockEntityRenderers.register((WritableRegistry<BlockEntityRendererProvider<?, ?>>) BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, type, provider);
	}

	/** Still and flowing textures {@code block/<name>_still} and {@code block/<name>_flow}, untinted. */
	private static void registerFluid(dev.hemicraft.logistics.oil.HCFluid.Kind kind, String name) {
		net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderingRegistry.register(kind.source(),
			new net.minecraft.client.renderer.block.FluidModel.Unbaked(
				new net.minecraft.client.resources.model.sprite.Material(dev.hemicraft.HeMiCraft.id("block/" + name + "_still")),
				new net.minecraft.client.resources.model.sprite.Material(dev.hemicraft.HeMiCraft.id("block/" + name + "_flow")),
				null, null));
	}
}

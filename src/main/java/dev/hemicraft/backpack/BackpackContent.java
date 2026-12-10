package dev.hemicraft.backpack;

import dev.hemicraft.HeMiCraft;
import dev.hemicraft.core.registry.Reg;
import dev.hemicraft.core.registry.Tab;
import java.util.EnumMap;
import java.util.Map;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import team.reborn.energy.api.EnergyStorage;
import team.reborn.energy.api.base.SimpleEnergyItem;

/** Backpacks and their modules (ADR-0038). */
public final class BackpackContent {
	public static final Map<BackpackTier, BackpackItem> BACKPACKS = new EnumMap<>(BackpackTier.class);
	public static final Map<BackpackTier, MenuType<BackpackMenu>> MENUS = new EnumMap<>(BackpackTier.class);
	public static final Map<BackpackModule, BackpackModuleItem> MODULES = new EnumMap<>(BackpackModule.class);

	static {
		for (BackpackTier tier : BackpackTier.values()) {
			BACKPACKS.put(tier, Reg.item(tier.id, p -> new BackpackItem(tier, p), new Item.Properties(), tier.names, Reg.ItemModel.FLAT, Tab.TOOLS));
			MENUS.put(tier, Registry.register(BuiltInRegistries.MENU, HeMiCraft.id(tier.id),
				new MenuType<>((id, inventory) -> new BackpackMenu(tier, id, inventory), FeatureFlags.VANILLA_SET)));
		}
		for (BackpackModule module : BackpackModule.values()) {
			MODULES.put(module, Reg.item(module.id + "_module", p -> new BackpackModuleItem(module, p), new Item.Properties().stacksTo(16),
				module.names, Reg.ItemModel.FLAT, Tab.TOOLS));
		}
	}

	private BackpackContent() {
	}

	public static void init() {
		for (BackpackItem item : BACKPACKS.values()) {
			EnergyStorage.ITEM.registerForItems((stack, context) ->
				SimpleEnergyItem.createStorage(context, item.capacity(), item.tier().packet(), 0), item);
		}
		PayloadTypeRegistry.serverboundPlay().register(OpenBackpackPayload.TYPE, OpenBackpackPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(OpenBackpackPayload.TYPE, (payload, context) -> BackpackItem.openCarried(context.player()));
	}
}

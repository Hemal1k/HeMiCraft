package dev.hemicraft.core.registry;

import dev.hemicraft.HeMiCraft;
import dev.hemicraft.energy.item.ElectricItem;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Registers one creative tab per {@link Tab} that has content. Must run after all content is registered. */
public final class CreativeTabs {
	private static final Map<Tab, ResourceKey<CreativeModeTab>> KEYS = new EnumMap<>(Tab.class);

	private CreativeTabs() {
	}

	public static ResourceKey<CreativeModeTab> key(Tab tab) {
		return KEYS.computeIfAbsent(tab, t -> ResourceKey.create(Registries.CREATIVE_MODE_TAB, HeMiCraft.id(t.id())));
	}

	public static String translationKey(Tab tab) {
		return "itemGroup." + HeMiCraft.MOD_ID + "." + tab.id();
	}

	public static void init() {
		for (Tab tab : Tab.values()) {
			List<Item> items = Reg.itemTabs().entrySet().stream().filter(e -> e.getValue() == tab).map(Map.Entry::getKey).toList();
			if (items.isEmpty()) {
				continue;
			}
			Item icon = items.getFirst();
			CreativeModeTab creativeTab = FabricCreativeModeTab.builder()
				.title(Component.translatable(translationKey(tab)))
				.icon(() -> new ItemStack(icon))
				.displayItems((parameters, output) -> items.forEach(item -> {
					if (item instanceof dev.hemicraft.core.item.CreativeStacks variants) {
						variants.creativeStacks().forEach(output::accept);
						return;
					}
					output.accept(item);
					if (item instanceof ElectricItem electric) {
						output.accept(electric.charge(new ItemStack(item)));
					}
				}))
				.build();
			Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, key(tab), creativeTab);
		}
	}
}

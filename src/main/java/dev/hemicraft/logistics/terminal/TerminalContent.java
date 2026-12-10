package dev.hemicraft.logistics.terminal;

import net.minecraft.world.item.Item;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.GlobalPos;
import dev.hemicraft.HeMiCraft;
import dev.hemicraft.core.registry.Reg;
import dev.hemicraft.core.registry.Tab;
import dev.hemicraft.machine.Machines;
import java.util.Set;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** The storage terminal (ADR-0061). */
public final class TerminalContent {
	public static final TerminalBlock TERMINAL = Reg.block("storage_terminal", TerminalBlock::new, Machines.properties(), "Storage Terminal",
		Reg.BlockModel.CUSTOM, Tab.LOGISTICS);
	public static final BlockEntityType<TerminalBlockEntity> TERMINAL_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
		HeMiCraft.id("storage_terminal"), new BlockEntityType<>(TerminalBlockEntity::new, Set.<Block>of(TERMINAL)));
	public static final MenuType<TerminalMenu> TERMINAL_MENU = Registry.register(BuiltInRegistries.MENU, HeMiCraft.id("storage_terminal"),
		new MenuType<>(TerminalMenu::new, FeatureFlags.VANILLA_SET));

	public static final DataComponentType<GlobalPos> LINK = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
		HeMiCraft.id("terminal_link"), DataComponentType.<GlobalPos>builder().persistent(GlobalPos.CODEC)
			.networkSynchronized(GlobalPos.STREAM_CODEC).build());
	public static final WirelessTerminalItem WIRELESS_TERMINAL = Reg.item("wireless_terminal", WirelessTerminalItem::new, new Item.Properties(),
		"Wireless Terminal", Reg.ItemModel.FLAT, Tab.LOGISTICS);

	private TerminalContent() {
	}

	public static void init() {
		TerminalPackets.init();
	}
}

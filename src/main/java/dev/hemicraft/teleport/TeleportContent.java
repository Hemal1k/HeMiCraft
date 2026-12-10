package dev.hemicraft.teleport;

import dev.hemicraft.HeMiCraft;
import dev.hemicraft.core.registry.Reg;
import dev.hemicraft.core.registry.Tab;
import dev.hemicraft.machine.Machines;
import java.util.Set;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** Phase 9 teleporter and frequency transmitter (ADR-0025). */
public final class TeleportContent {
	public static final TeleporterBlock TELEPORTER = Reg.block("teleporter", TeleporterBlock::new, Machines.properties(),
		"Teleporter", Reg.BlockModel.CUBE, Tab.MACHINES);
	public static final BlockEntityType<TeleporterBlockEntity> TELEPORTER_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, HeMiCraft.id("teleporter"),
		new BlockEntityType<>(TeleporterBlockEntity::new, Set.<Block>of(TELEPORTER)));
	public static final FrequencyTransmitterItem FREQUENCY_TRANSMITTER = Reg.item("frequency_transmitter",
		FrequencyTransmitterItem::new, new Item.Properties().stacksTo(1),
		"Frequency Transmitter", Reg.ItemModel.FLAT, Tab.MACHINES);

	private TeleportContent() {
	}

	public static void init() {
	}
}

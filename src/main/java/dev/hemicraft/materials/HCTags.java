package dev.hemicraft.materials;

import dev.hemicraft.HeMiCraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * Tag keys. Material tags follow the common {@code c:} convention ({@code c:ingots/tin}, {@code c:ores/tin}, ...)
 * so other mods' materials are accepted in our recipes and ours in theirs (docs/design/architecture.md).
 */
public final class HCTags {
	/** Gems that can hold a charge: diamond and the gems of the mod. */
	public static final TagKey<Item> CRYSTAL_GEMS = TagKey.create(Registries.ITEM, HeMiCraft.id("crystal_gems"));
	/** Machines the world map remembers. */
	public static final TagKey<Block> SHOWN_ON_MAP = TagKey.create(Registries.BLOCK, HeMiCraft.id("shown_on_map"));
	/** Blocks a storage terminal looks into. */
	public static final TagKey<Block> TERMINAL_STORAGE = TagKey.create(Registries.BLOCK, HeMiCraft.id("terminal_storage"));
	public static final TagKey<Block> RUBBER_LOGS_BLOCK = TagKey.create(Registries.BLOCK, HeMiCraft.id("rubber_logs"));
	public static final TagKey<Item> RUBBER_LOGS = TagKey.create(Registries.ITEM, HeMiCraft.id("rubber_logs"));
	public static final TagKey<Item> SILICON = commonItem("silicon");
	public static final TagKey<Item> RUBBER = commonItem("rubbers");

	private HCTags() {
	}

	public static TagKey<Item> commonItem(String path) {
		return TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", path));
	}

	public static TagKey<Block> commonBlock(String path) {
		return TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("c", path));
	}

	public static TagKey<Item> ingots(String material) {
		return commonItem("ingots/" + material);
	}

	public static TagKey<Item> nuggets(String material) {
		return commonItem("nuggets/" + material);
	}

	public static TagKey<Item> dusts(String material) {
		return commonItem("dusts/" + material);
	}

	public static TagKey<Item> plates(String material) {
		return commonItem("plates/" + material);
	}

	public static TagKey<Item> gears(String material) {
		return commonItem("gears/" + material);
	}

	public static TagKey<Item> gems(String material) {
		return commonItem("gems/" + material);
	}

	public static TagKey<Item> rawMaterials(String material) {
		return commonItem("raw_materials/" + material);
	}

	public static TagKey<Item> oreItems(String material) {
		return commonItem("ores/" + material);
	}

	public static TagKey<Block> ores(String material) {
		return commonBlock("ores/" + material);
	}

	public static TagKey<Block> storageBlocks(String material) {
		return commonBlock("storage_blocks/" + material);
	}

	public static TagKey<Item> storageBlockItems(String material) {
		return commonItem("storage_blocks/" + material);
	}
}

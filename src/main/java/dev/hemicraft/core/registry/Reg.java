package dev.hemicraft.core.registry;

import dev.hemicraft.HeMiCraft;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.jspecify.annotations.Nullable;

/**
 * Registration helpers. Every block and item registered here also records the metadata the data generators need
 * (names in all languages, model kind, creative tab), so adding content touches one place.
 */
public final class Reg {
	/** How the datagen should build a block's model. {@code CUSTOM} = the datagen has an explicit case for it. */
	public enum BlockModel { CUBE, CUSTOM }

	/** How the datagen should build an item's model. */
	public enum ItemModel { FLAT, HANDHELD, CUSTOM }

	public record BlockInfo(Block block, String name, String names, BlockModel model, @Nullable Item item, @Nullable Tab tab) {
	}

	public record ItemInfo(Item item, String name, String names, ItemModel model, @Nullable Tab tab) {
	}

	private static final Map<Block, BlockInfo> BLOCKS = new LinkedHashMap<>();
	private static final Map<Item, ItemInfo> ITEMS = new LinkedHashMap<>();
	private static final Map<Item, Tab> ITEM_TABS = new LinkedHashMap<>();

	private Reg() {
	}

	/** Registers a block with a plain {@link BlockItem}. */
	public static <B extends Block> B block(String name, Function<BlockBehaviour.Properties, B> factory, BlockBehaviour.Properties properties,
			String names, BlockModel model, Tab tab) {
		return block(name, factory, properties, names, model, tab, BlockItem::new);
	}

	/** Registers a block with a custom block item factory, or without an item when {@code itemFactory} is null. */
	public static <B extends Block> B block(String name, Function<BlockBehaviour.Properties, B> factory, BlockBehaviour.Properties properties,
			String names, BlockModel model, @Nullable Tab tab, @Nullable BiFunction<Block, Item.Properties, Item> itemFactory) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, HeMiCraft.id(name));
		B block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
		Item item = null;
		if (itemFactory != null) {
			ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, HeMiCraft.id(name));
			Item.Properties itemProperties = new Item.Properties().useBlockDescriptionPrefix().setId(itemKey);
			item = itemFactory.apply(block, itemProperties);
			if (item instanceof BlockItem blockItem) {
				blockItem.registerBlocks(Item.BY_BLOCK, item);
			}
			Registry.register(BuiltInRegistries.ITEM, itemKey, item);
			if (tab != null) {
				ITEM_TABS.put(item, tab);
			}
		}
		BLOCKS.put(block, new BlockInfo(block, name, names, model, item, tab));
		return block;
	}

	public static Item item(String name, String names, ItemModel model, Tab tab) {
		return item(name, Item::new, new Item.Properties(), names, model, tab);
	}

	public static <I extends Item> I item(String name, Function<Item.Properties, I> factory, Item.Properties properties, String names,
			ItemModel model, @Nullable Tab tab) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, HeMiCraft.id(name));
		I item = Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
		ITEMS.put(item, new ItemInfo(item, name, names, model, tab));
		if (tab != null) {
			ITEM_TABS.put(item, tab);
		}
		return item;
	}

	public static Map<Block, BlockInfo> blocks() {
		return Collections.unmodifiableMap(BLOCKS);
	}

	public static Map<Item, ItemInfo> items() {
		return Collections.unmodifiableMap(ITEMS);
	}

	/** All items (including block items) in registration order, with their creative tab. */
	public static Map<Item, Tab> itemTabs() {
		return Collections.unmodifiableMap(ITEM_TABS);
	}
}

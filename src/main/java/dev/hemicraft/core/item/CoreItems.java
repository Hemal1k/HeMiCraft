package dev.hemicraft.core.item;

import dev.hemicraft.core.registry.Reg;
import dev.hemicraft.core.registry.Tab;
import net.minecraft.world.item.Item;

/** Tools shared by all modules. */
public final class CoreItems {
	public static final Item WRENCH = Reg.item("wrench", WrenchItem::new, new Item.Properties().stacksTo(1),
		"Wrench", Reg.ItemModel.HANDHELD, Tab.TOOLS);

	private CoreItems() {
	}

	public static void init() {
		// class loading registers the items
	}
}

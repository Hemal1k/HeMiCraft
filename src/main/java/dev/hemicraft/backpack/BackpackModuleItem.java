package dev.hemicraft.backpack;

import net.minecraft.world.item.Item;

/** A {@link BackpackModule} to put into the module slots of a backpack. */
public class BackpackModuleItem extends Item {
	private final BackpackModule module;

	public BackpackModuleItem(BackpackModule module, Properties properties) {
		super(properties);
		this.module = module;
	}

	public BackpackModule module() {
		return module;
	}
}

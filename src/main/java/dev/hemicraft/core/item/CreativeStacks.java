package dev.hemicraft.core.item;

import java.util.List;
import net.minecraft.world.item.ItemStack;

/** An item that shows these stacks in its creative tab instead of its plain stack. */
public interface CreativeStacks {
	List<ItemStack> creativeStacks();
}

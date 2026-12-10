package dev.hemicraft.materials;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import org.jspecify.annotations.Nullable;

/**
 * Forge hammer: a crafting tool that turns ingots into plates before the compressor is available.
 * It stays in the crafting grid and loses one durability point per craft.
 */
public class ForgeHammerItem extends Item {
	public ForgeHammerItem(Properties properties) {
		super(properties);
	}

	@Override
	public @Nullable ItemStackTemplate getCraftingRemainder(ItemStack stack) {
		int damage = stack.getDamageValue() + 1;
		if (damage >= stack.getMaxDamage()) {
			return null;
		}
		ItemStack copy = stack.copyWithCount(1);
		copy.setDamageValue(damage);
		return ItemStackTemplate.fromNonEmptyStack(copy);
	}
}

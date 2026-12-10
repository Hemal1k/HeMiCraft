package dev.hemicraft.nuclear;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * An item that goes into a reactor slot. Its wear (fuel seconds used, reflector pulses, stored heat) is the vanilla
 * damage value, so the durability bar shows it without extra code.
 */
public class ReactorComponentItem extends Item {
	public final ReactorComponent component;

	public ReactorComponentItem(ReactorComponent component, Properties properties) {
		super(component.hasBar() ? properties.durability(component.max) : properties);
		this.component = component;
	}

	public static int value(ItemStack stack) {
		return stack.getDamageValue();
	}

	public static void setValue(ItemStack stack, int value) {
		stack.setDamageValue(value);
	}
}

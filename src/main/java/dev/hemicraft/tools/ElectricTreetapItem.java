package dev.hemicraft.tools;

import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.energy.item.ElectricItem;
import dev.hemicraft.materials.TreetapItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

/** The treetap powered by EU: {@link #COST} EU per tapped resin spot, never wears out. */
public class ElectricTreetapItem extends TreetapItem implements ElectricItem {
	public static final long COST = 50;
	private final long capacity;

	public ElectricTreetapItem(long capacity, Item.Properties properties) {
		super(properties.stacksTo(1));
		this.capacity = capacity;
	}

	@Override
	public EnergyTier tier() {
		return EnergyTier.LV;
	}

	@Override
	public long capacity() {
		return capacity;
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		ItemStack stack = context.getItemInHand();
		if (!canUse(stack, context.getPlayer(), COST)) {
			return InteractionResult.PASS;
		}
		InteractionResult result = super.useOn(context);
		if (result.consumesAction() && !context.getLevel().isClientSide()) {
			use(stack, context.getPlayer(), COST);
		}
		return result;
	}

	@Override
	public boolean isBarVisible(ItemStack stack) {
		return true;
	}

	@Override
	public int getBarWidth(ItemStack stack) {
		return energyBarWidth(stack);
	}

	@Override
	public int getBarColor(ItemStack stack) {
		return energyBarColor(stack);
	}
}

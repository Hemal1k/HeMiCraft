package dev.hemicraft.tools;

import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.core.item.WrenchItem;
import dev.hemicraft.energy.item.ElectricItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

/** The wrench powered by EU: same rotation rules, {@link #COST} EU per turn instead of nothing. */
public class ElectricWrenchItem extends WrenchItem implements ElectricItem {
	public static final long COST = 100;
	private final long capacity;

	public ElectricWrenchItem(long capacity, Item.Properties properties) {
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

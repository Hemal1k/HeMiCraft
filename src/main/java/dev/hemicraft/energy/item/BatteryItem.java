package dev.hemicraft.energy.item;

import dev.hemicraft.api.energy.EnergyTier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Rechargeable energy item. Stores its charge in Team Reborn's energy component, so other mods' chargers and tools
 * see it too. Transfer rate per tick is one packet of the item's tier.
 */
public class BatteryItem extends Item implements ElectricItem {
	private final EnergyTier tier;
	private final long capacity;

	public BatteryItem(EnergyTier tier, long capacity, Item.Properties properties) {
		super(properties.stacksTo(1));
		this.tier = tier;
		this.capacity = capacity;
	}

	@Override
	public EnergyTier tier() {
		return tier;
	}

	@Override
	public long capacity() {
		return capacity;
	}

	@Override
	public long getEnergyMaxOutput(ItemStack stack) {
		return tier.packet();
	}

	/** A copy of this battery fully charged (creative tab, recipes in tests). */
	public ItemStack charged() {
		ItemStack stack = new ItemStack(this);
		setStoredEnergy(stack, capacity);
		return stack;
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

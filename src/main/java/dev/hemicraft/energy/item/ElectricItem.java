package dev.hemicraft.energy.item;

import dev.hemicraft.api.energy.EnergyTier;
import net.fabricmc.fabric.api.item.v1.FabricItem;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import team.reborn.energy.api.base.SimpleEnergyItem;

/**
 * An item that holds EU in Team Reborn's energy component: batteries, electric tools and armour. Charged in any
 * machine charge slot (ours or another mod's); tools spend their charge instead of durability.
 */
public interface ElectricItem extends SimpleEnergyItem, FabricItem {
	EnergyTier tier();

	long capacity();

	@Override
	default long getEnergyCapacity(ItemStack stack) {
		return capacity();
	}

	@Override
	default long getEnergyMaxInput(ItemStack stack) {
		return tier().packet();
	}

	@Override
	default long getEnergyMaxOutput(ItemStack stack) {
		return 0;
	}

	/** Whether {@code stack} can pay {@code cost} (creative players always can). */
	default boolean canUse(ItemStack stack, @Nullable LivingEntity user, long cost) {
		return user instanceof Player player && player.getAbilities().instabuild || getStoredEnergy(stack) >= cost;
	}

	/** Spends {@code cost} if the stack holds it (nothing for creative players); returns whether the use is paid. */
	default boolean use(ItemStack stack, @Nullable LivingEntity user, long cost) {
		if (user instanceof Player player && player.getAbilities().instabuild) {
			return true;
		}
		return tryUseEnergy(stack, cost);
	}

	/** A copy of {@code stack} fully charged (creative tab, tests). */
	default ItemStack charge(ItemStack stack) {
		setStoredEnergy(stack, capacity());
		return stack;
	}

	/** A changing charge does not make the held item bob. */
	@Override
	default boolean allowComponentsUpdateAnimation(Player player, InteractionHand hand, ItemStack oldStack, ItemStack newStack) {
		return false;
	}

	/** A pack or backpack charging the tool does not interrupt mining. */
	@Override
	default boolean allowContinuingBlockBreaking(Player player, ItemStack oldStack, ItemStack newStack) {
		return oldStack.is(newStack.getItem());
	}

	/** Energy bar width (13 = full) for {@code Item#getBarWidth}. */
	default int energyBarWidth(ItemStack stack) {
		return Math.round(13.0F * getStoredEnergy(stack) / capacity());
	}

	/** Energy bar colour, red when empty to green when full, for {@code Item#getBarColor}. */
	default int energyBarColor(ItemStack stack) {
		return Mth.hsvToRgb((float) getStoredEnergy(stack) / capacity() / 3.0F, 1.0F, 1.0F);
	}
}

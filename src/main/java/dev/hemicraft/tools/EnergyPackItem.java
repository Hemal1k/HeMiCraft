package dev.hemicraft.tools;

import dev.hemicraft.HeMiCraft;
import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.energy.item.BatteryItem;
import dev.hemicraft.energy.item.ElectricItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.Equippable;

/**
 * BatPack, advanced BatPack and LapPack (ADR-0021): a battery worn on the back that charges the electric tools in the
 * wearer's hands each tick, up to its tier's packet. It can also be used as a battery in machine slots.
 */
public class EnergyPackItem extends Item implements ElectricItem {
	private final EnergyTier tier;
	private final long capacity;

	public EnergyPackItem(EnergyTier tier, long capacity, String asset, Item.Properties properties) {
		super(backItem(properties, asset));
		this.tier = tier;
		this.capacity = capacity;
	}

	/** Chest-slot equipment rendered with {@code asset}, without armour points or durability. */
	public static Item.Properties backItem(Item.Properties properties, String asset) {
		return properties.stacksTo(1).component(DataComponents.EQUIPPABLE, Equippable.builder(EquipmentSlot.CHEST)
			.setEquipSound(SoundEvents.ARMOR_EQUIP_GENERIC)
			.setAsset(ResourceKey.create(EquipmentAssets.ROOT_ID, HeMiCraft.id(asset)))
			.setDamageOnHurt(false).build());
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

	@Override
	public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, EquipmentSlot slot) {
		if (slot == EquipmentSlot.CHEST && entity instanceof LivingEntity wearer) {
			for (InteractionHand hand : InteractionHand.values()) {
				chargeHeld(stack, wearer.getItemInHand(hand));
			}
		}
	}

	/** Moves at most one packet from the pack into {@code target} if that is an electric tool or armour piece. */
	public void chargeHeld(ItemStack pack, ItemStack target) {
		if (!(target.getItem() instanceof ElectricItem electric) || electric instanceof BatteryItem || electric instanceof EnergyPackItem) {
			return;
		}
		long room = electric.capacity() - electric.getStoredEnergy(target);
		long amount = Math.min(Math.min(tier.packet(), electric.tier().packet()), Math.min(room, getStoredEnergy(pack)));
		if (amount > 0) {
			setStoredEnergy(pack, getStoredEnergy(pack) - amount);
			electric.setStoredEnergy(target, electric.getStoredEnergy(target) + amount);
		}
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

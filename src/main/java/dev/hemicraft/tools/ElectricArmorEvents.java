package dev.hemicraft.tools;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * Damage hooks for electric armour (ADR-0021): powered nano or quantum boots cancel fall damage, a full powered
 * QuantumSuit cancels every hit that armour can stop, and every other hit drains each worn piece by its share.
 */
public final class ElectricArmorEvents {
	private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

	private ElectricArmorEvents() {
	}

	public static void register() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(ElectricArmorEvents::allowDamage);
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> afterDamage(entity, source, base));
	}

	/** Returns false when the armour absorbs the whole hit. */
	public static boolean allowDamage(LivingEntity entity, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.IS_FALL)) {
			ItemStack boots = entity.getItemBySlot(EquipmentSlot.FEET);
			if (boots.getItem() instanceof ElectricArmorItem armor && armor.isPowered(boots)) {
				armor.drain(boots, cost(armor, amount, 1.0));
				return false;
			}
			return true;
		}
		if (source.is(DamageTypeTags.BYPASSES_ARMOR) || !fullQuantum(entity)) {
			return true;
		}
		for (EquipmentSlot slot : ARMOR) {
			ItemStack stack = entity.getItemBySlot(slot);
			ElectricArmorItem armor = (ElectricArmorItem) stack.getItem();
			armor.drain(stack, cost(armor, amount, armor.share()));
		}
		return false;
	}

	public static void afterDamage(LivingEntity entity, DamageSource source, float base) {
		if (source.is(DamageTypeTags.BYPASSES_ARMOR)) {
			return;
		}
		for (EquipmentSlot slot : ARMOR) {
			ItemStack stack = entity.getItemBySlot(slot);
			if (stack.getItem() instanceof ElectricArmorItem armor && armor.isPowered(stack)) {
				armor.drain(stack, cost(armor, base, armor.share()));
				armor.syncAttributes(stack);
			}
		}
	}

	private static boolean fullQuantum(LivingEntity entity) {
		for (EquipmentSlot slot : ARMOR) {
			ItemStack stack = entity.getItemBySlot(slot);
			if (!(stack.getItem() instanceof ElectricArmorItem armor) || armor.suit() != ElectricArmorItem.Suit.QUANTUM
				|| !armor.isPowered(stack)) {
				return false;
			}
		}
		return true;
	}

	private static long cost(ElectricArmorItem armor, float damage, double share) {
		return Math.max(1, Math.round(damage * share * armor.suit().euPerDamage()));
	}
}

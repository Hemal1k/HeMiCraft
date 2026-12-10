package dev.hemicraft.tools;

import dev.hemicraft.HeMiCraft;
import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.energy.item.ElectricItem;
import java.util.Map;
import java.util.Objects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.Level;
import net.minecraft.core.component.DataComponents;

/**
 * NanoSuit and QuantumSuit pieces (ADR-0021). No durability: armour points apply only while the piece holds enough
 * EU for one point of damage, and every hit drains EU instead of wearing the piece out ({@link ElectricArmorEvents}).
 */
public class ElectricArmorItem extends Item implements ElectricItem {
	public static final String NIGHT_VISION = "message." + HeMiCraft.MOD_ID + ".armor.night_vision";
	private static final String NIGHT_VISION_TAG = "night_vision";
	/** The quantum helmet eats once the food level drops to this (one shank missing). */
	public static final int FEED_BELOW = 18;
	public static final long FEED_EU = 1_000;

	/** One suit: tier, capacity per piece, EU per absorbed damage point and vanilla-scale armour values. */
	public enum Suit {
		NANO("nano", EnergyTier.HV, 1_000_000, 5_000, 2.0F, 0.0F),
		QUANTUM("quantum", EnergyTier.EV, 10_000_000, 20_000, 4.0F, 0.1F);

		private final EnergyTier tier;
		private final long capacity;
		private final long euPerDamage;
		private final ArmorMaterial material;

		Suit(String id, EnergyTier tier, long capacity, long euPerDamage, float toughness, float knockback) {
			this.tier = tier;
			this.capacity = capacity;
			this.euPerDamage = euPerDamage;
			ResourceKey<EquipmentAsset> asset = ResourceKey.create(EquipmentAssets.ROOT_ID, HeMiCraft.id(id));
			Map<ArmorType, Integer> defense = Map.of(ArmorType.HELMET, 3, ArmorType.CHESTPLATE, 8, ArmorType.LEGGINGS, 6,
				ArmorType.BOOTS, 3, ArmorType.BODY, 11);
			this.material = new ArmorMaterial(1, defense, 0, SoundEvents.ARMOR_EQUIP_IRON, toughness, knockback,
				ItemTags.REPAIRS_IRON_ARMOR, asset);
		}

		public long euPerDamage() {
			return euPerDamage;
		}

		public ResourceKey<EquipmentAsset> asset() {
			return material.assetId();
		}

		public Holder<SoundEvent> equipSound() {
			return material.equipSound();
		}
	}

	private final Suit suit;
	private final ArmorType type;
	private final ItemAttributeModifiers powered;

	public ElectricArmorItem(Suit suit, ArmorType type, Item.Properties properties) {
		super(withArmor(properties, suit, type));
		this.suit = suit;
		this.type = type;
		this.powered = attributes(suit, type);
	}

	private static Item.Properties withArmor(Item.Properties properties, Suit suit, ArmorType type) {
		return properties.stacksTo(1).attributes(attributes(suit, type)).component(DataComponents.EQUIPPABLE,
			Equippable.builder(type.getSlot()).setEquipSound(suit.equipSound()).setAsset(suit.asset()).setDamageOnHurt(false).build());
	}

	/** Armour points plus the quantum leg speed and boot jump bonuses. */
	private static ItemAttributeModifiers attributes(Suit suit, ArmorType type) {
		ItemAttributeModifiers base = suit.material.createAttributes(type);
		if (suit != Suit.QUANTUM || type != ArmorType.LEGGINGS && type != ArmorType.BOOTS) {
			return base;
		}
		ItemAttributeModifiers.Builder builder = ItemAttributeModifiers.builder();
		base.modifiers().forEach(entry -> builder.add(entry.attribute(), entry.modifier(), entry.slot()));
		if (type == ArmorType.LEGGINGS) {
			builder.add(Attributes.MOVEMENT_SPEED, new AttributeModifier(HeMiCraft.id("quantum_legs_speed"), 0.25,
				AttributeModifier.Operation.ADD_MULTIPLIED_BASE), EquipmentSlotGroup.LEGS);
		} else {
			builder.add(Attributes.JUMP_STRENGTH, new AttributeModifier(HeMiCraft.id("quantum_boots_jump"), 0.3,
				AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.FEET);
		}
		return builder.build();
	}

	public Suit suit() {
		return suit;
	}

	public ArmorType type() {
		return type;
	}

	@Override
	public EnergyTier tier() {
		return suit.tier;
	}

	@Override
	public long capacity() {
		return suit.capacity;
	}

	/** Share of a hit this piece takes (IC2 split: helmet and boots 15 %, chestplate 40 %, leggings 30 %). */
	public double share() {
		return switch (type) {
			case HELMET, BOOTS -> 0.15;
			case CHESTPLATE -> 0.4;
			default -> 0.3;
		};
	}

	/** Whether the piece holds enough EU to absorb one point of damage. */
	public boolean isPowered(ItemStack stack) {
		return getStoredEnergy(stack) >= suit.euPerDamage;
	}

	/** Spends up to {@code amount}, emptying the piece if it holds less. */
	public void drain(ItemStack stack, long amount) {
		setStoredEnergy(stack, Math.max(0, getStoredEnergy(stack) - amount));
	}

	/** Puts the powered or the empty attribute set on the stack, so armour vanishes when the charge runs out. */
	public void syncAttributes(ItemStack stack) {
		ItemAttributeModifiers wanted = isPowered(stack) ? powered : ItemAttributeModifiers.EMPTY;
		if (!Objects.equals(stack.get(DataComponents.ATTRIBUTE_MODIFIERS), wanted)) {
			stack.set(DataComponents.ATTRIBUTE_MODIFIERS, wanted);
		}
	}

	public static boolean nightVision(ItemStack stack) {
		return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getBooleanOr(NIGHT_VISION_TAG, false);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (type != ArmorType.HELMET || !player.isShiftKeyDown()) {
			return super.use(level, player, hand);
		}
		if (!level.isClientSide()) {
			boolean on = !nightVision(stack);
			CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean(NIGHT_VISION_TAG, on));
			player.sendOverlayMessage(Component.translatable(NIGHT_VISION + (on ? ".on" : ".off")).withStyle(ChatFormatting.AQUA));
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, EquipmentSlot slot) {
		syncAttributes(stack);
		if (slot != type.getSlot() || !(entity instanceof LivingEntity wearer)) {
			return;
		}
		switch (type) {
			case HELMET -> helmet(stack, wearer);
			case CHESTPLATE -> {
				if (suit == Suit.QUANTUM && wearer.isOnFire() && use(stack, wearer, 100)) {
					wearer.clearFire();
				}
			}
			case LEGGINGS -> {
				if (suit == Suit.QUANTUM && wearer.isSprinting()) {
					use(stack, wearer, 5);
				}
			}
			default -> {
			}
		}
	}

	private void helmet(ItemStack stack, LivingEntity wearer) {
		if (nightVision(stack) && use(stack, wearer, 1)) {
			MobEffectInstance current = wearer.getEffect(MobEffects.NIGHT_VISION);
			if (current == null || current.getDuration() < 220) {
				wearer.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 300, 0, true, false));
			}
		}
		if (suit != Suit.QUANTUM) {
			return;
		}
		if (wearer.getAirSupply() < wearer.getMaxAirSupply() / 2 && use(stack, wearer, 1_000)) {
			wearer.setAirSupply(wearer.getMaxAirSupply());
		}
		for (Holder<MobEffect> bad : java.util.List.of(MobEffects.POISON, MobEffects.WITHER, MobEffects.HUNGER)) {
			if (wearer.hasEffect(bad) && use(stack, wearer, 10_000)) {
				wearer.removeEffect(bad);
			}
		}
		if (wearer instanceof Player player) {
			feed(stack, player);
		}
	}

	/** Quantum helmet (ADR-0035): eats a filled tin can from the inventory as soon as a full shank is missing. */
	private void feed(ItemStack helmet, Player player) {
		if (player.getFoodData().getFoodLevel() > FEED_BELOW || getStoredEnergy(helmet) < FEED_EU) {
			return;
		}
		var inventory = player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack can = inventory.getItem(i);
			if (can.is(dev.hemicraft.processing.ProcessingContent.FILLED_TIN_CAN)) {
				FoodProperties food = can.get(DataComponents.FOOD);
				if (food == null || !use(helmet, player, FEED_EU)) {
					return;
				}
				player.getFoodData().eat(food);
				can.shrink(1);
				inventory.placeItemBackInInventory(new ItemStack(dev.hemicraft.processing.ProcessingContent.TIN_CAN),
					net.minecraft.util.Prediction.SERVER_ONLY);
				player.level().playSound(null, player.blockPosition(), SoundEvents.GENERIC_EAT.value(), player.getSoundSource(), 0.5F, 1.0F);
				return;
			}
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

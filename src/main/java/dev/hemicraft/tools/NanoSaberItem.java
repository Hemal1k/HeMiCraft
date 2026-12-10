package dev.hemicraft.tools;

import dev.hemicraft.HeMiCraft;
import dev.hemicraft.api.energy.EnergyTier;
import java.util.Objects;
import net.minecraft.world.item.Item;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;

/**
 * Electric sword (ADR-0033). Right-click switches the blade on: it then hits for {@link #ACTIVE_DAMAGE}, costs
 * {@link #cost()} EU per hit and {@link #DRAIN} EU per tick, and glows. Off, it is a weak club that costs nothing. It
 * switches itself off when it leaves the main hand or runs out of energy.
 */
public class NanoSaberItem extends ElectricToolItem {
	public static final String MESSAGE = "message." + HeMiCraft.MOD_ID + ".nano_saber";
	private static final String ACTIVE_TAG = "active";
	/** Total attack damage switched on and off (a player's bare hand adds 1 to the modifier). */
	public static final float ACTIVE_DAMAGE = 12.0F;
	public static final float IDLE_DAMAGE = 4.0F;
	public static final long DRAIN = 8;
	private static final float SPEED = -2.4F;
	private static final ItemAttributeModifiers ACTIVE = attributes(ACTIVE_DAMAGE);
	private static final ItemAttributeModifiers IDLE = attributes(IDLE_DAMAGE);

	public NanoSaberItem(EnergyTier tier, long capacity, long cost, Item.Properties properties) {
		super(tier, capacity, cost, properties.attributes(IDLE));
	}

	private static ItemAttributeModifiers attributes(float damage) {
		return ItemAttributeModifiers.builder()
			.add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_ID, damage - 1, AttributeModifier.Operation.ADD_VALUE),
				EquipmentSlotGroup.MAINHAND)
			.add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_ID, SPEED, AttributeModifier.Operation.ADD_VALUE),
				EquipmentSlotGroup.MAINHAND)
			.build();
	}

	public static boolean isActive(ItemStack stack) {
		return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getBooleanOr(ACTIVE_TAG, false);
	}

	/** Switches the blade and puts the matching damage and glint on the stack. */
	public static void setActive(ItemStack stack, boolean active) {
		CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
			if (active) {
				tag.putBoolean(ACTIVE_TAG, true);
			} else {
				tag.remove(ACTIVE_TAG);
			}
		});
		ItemAttributeModifiers wanted = active ? ACTIVE : IDLE;
		if (!Objects.equals(stack.get(DataComponents.ATTRIBUTE_MODIFIERS), wanted)) {
			stack.set(DataComponents.ATTRIBUTE_MODIFIERS, wanted);
		}
		if (active) {
			stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		} else {
			stack.remove(DataComponents.ENCHANTMENT_GLINT_OVERRIDE);
		}
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (hand != InteractionHand.MAIN_HAND) {
			return InteractionResult.PASS;
		}
		if (!level.isClientSide()) {
			boolean was = isActive(stack);
			boolean on = !was && canUse(stack, player, cost());
			setActive(stack, on);
			player.sendOverlayMessage(Component.translatable(MESSAGE + (on ? ".on" : was ? ".off" : ".empty"))
				.withStyle(on ? ChatFormatting.GREEN : ChatFormatting.GRAY));
			level.playSound(null, player.blockPosition(), on ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS,
				0.4F, on ? 2.0F : 1.6F);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, EquipmentSlot slot) {
		if (!isActive(stack)) {
			return;
		}
		LivingEntity holder = entity instanceof LivingEntity living ? living : null;
		if (slot != EquipmentSlot.MAINHAND || !use(stack, holder, DRAIN)) {
			setActive(stack, false);
		}
	}

	@Override
	public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		if (isActive(stack) && !use(stack, attacker, cost())) {
			setActive(stack, false);
		}
	}

	/** The saber is a weapon, not a mining tool: breaking blocks costs nothing. */
	@Override
	public boolean mineBlock(ItemStack stack, Level level, net.minecraft.world.level.block.state.BlockState state, net.minecraft.core.BlockPos pos,
			LivingEntity miner) {
		return true;
	}
}

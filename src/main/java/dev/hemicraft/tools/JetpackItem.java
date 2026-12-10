package dev.hemicraft.tools;

import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.energy.item.ElectricItem;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Electric jetpack (ADR-0021): while worn and the jump key is held it lifts the player for {@link #COST} EU per tick.
 * The lift itself is applied by the client (the player's movement is client side); the server pays the EU and clears
 * fall distance from the last input the client sent.
 */
public class JetpackItem extends Item implements ElectricItem {
	public static final long COST = 8;
	public static final double LIFT = 0.15;
	public static final double MAX_RISE = 0.4;
	private final long capacity;

	public JetpackItem(long capacity, Item.Properties properties) {
		super(EnergyPackItem.backItem(properties, "jetpack"));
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

	/** Whether {@code player} would be lifted this tick (worn, jump held, charged, not gliding). */
	public static boolean thrusting(Player player, boolean jump) {
		ItemStack stack = player.getItemBySlot(EquipmentSlot.CHEST);
		return jump && stack.getItem() instanceof JetpackItem jetpack && !player.isFallFlying() && !player.getAbilities().flying
			&& jetpack.canUse(stack, player, COST);
	}

	/** Upward velocity after one tick of thrust. */
	public static Vec3 lift(Vec3 motion) {
		return new Vec3(motion.x, Math.min(motion.y + LIFT, MAX_RISE), motion.z);
	}

	@Override
	public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, EquipmentSlot slot) {
		if (slot == EquipmentSlot.CHEST && entity instanceof ServerPlayer player && thrusting(player, player.getLastClientInput().jump())) {
			use(stack, player, COST);
			player.resetFallDistance();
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

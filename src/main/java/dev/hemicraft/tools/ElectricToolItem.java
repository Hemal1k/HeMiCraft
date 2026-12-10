package dev.hemicraft.tools;

import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.energy.item.ElectricItem;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Base of the electric tools (ADR-0020): no durability, every mined block or hit costs {@link #cost()} EU, and an empty
 * tool mines no better than a bare hand.
 */
public class ElectricToolItem extends Item implements ElectricItem {
	private final EnergyTier tier;
	private final long capacity;
	private final long cost;

	public ElectricToolItem(EnergyTier tier, long capacity, long cost, Item.Properties properties) {
		super(properties.stacksTo(1));
		this.tier = tier;
		this.capacity = capacity;
		this.cost = cost;
	}

	@Override
	public EnergyTier tier() {
		return tier;
	}

	@Override
	public long capacity() {
		return capacity;
	}

	/** EU per mined block or hit. */
	public long cost() {
		return cost;
	}

	@Override
	public float getDestroySpeed(ItemStack stack, BlockState state) {
		return getStoredEnergy(stack) >= cost ? super.getDestroySpeed(stack, state) : 1.0F;
	}

	@Override
	public boolean isCorrectToolForDrops(ItemStack stack, BlockState state) {
		return getStoredEnergy(stack) >= cost && super.isCorrectToolForDrops(stack, state);
	}

	@Override
	public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity miner) {
		if (!level.isClientSide() && state.getDestroySpeed(level, pos) != 0.0F) {
			use(stack, miner, cost);
		}
		return true;
	}

	@Override
	public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		use(stack, attacker, cost);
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

package dev.hemicraft.tools;

import dev.hemicraft.api.energy.EnergyTier;
import net.minecraft.world.item.Item;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Shearable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gameevent.GameEvent;

/** Electric axe that also cuts leaves, wool and cobwebs fast and shears sheep and other shearable mobs. */
public class ChainsawItem extends ElectricToolItem {
	public ChainsawItem(EnergyTier tier, long capacity, long cost, Item.Properties properties) {
		super(tier, capacity, cost, properties);
	}

	@Override
	public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
		if (!(target instanceof Shearable shearable) || !shearable.readyForShearing() || !canUse(stack, player, cost())) {
			return InteractionResult.PASS;
		}
		if (player.level() instanceof ServerLevel level) {
			shearable.shear(level, SoundSource.PLAYERS, stack);
			target.gameEvent(GameEvent.SHEAR, player);
			use(stack, player, cost());
		}
		return InteractionResult.SUCCESS;
	}
}

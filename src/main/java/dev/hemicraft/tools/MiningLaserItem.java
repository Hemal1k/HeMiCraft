package dev.hemicraft.tools;

import net.minecraft.server.level.ServerPlayer;
import dev.hemicraft.HeMiCraft;
import dev.hemicraft.api.energy.EnergyTier;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Mining laser (IC2): a beam that breaks up to {@value #BLOCKS} blocks in a line, as far as {@value #RANGE} blocks away. It stops at
 * fluids, at blocks with contents (chests, machines) and at anything harder than {@value #HARDEST}. Drops fall where the blocks were.
 */
public class MiningLaserItem extends ElectricToolItem {
	public static final int RANGE = 32;
	public static final int BLOCKS = 8;
	public static final float HARDEST = 20.0F;
	public static final String EMPTY = "message." + HeMiCraft.MOD_ID + ".mining_laser.empty";

	public MiningLaserItem(Item.Properties properties) {
		super(EnergyTier.MV, 300_000, 1250, properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!(level instanceof ServerLevel server)) {
			return InteractionResult.SUCCESS;
		}
		if (player.getCooldowns().isOnCooldown(stack)) {
			return InteractionResult.FAIL;
		}
		if (!use(stack, player, cost())) {
			player.sendOverlayMessage(Component.translatable(EMPTY).withStyle(ChatFormatting.RED));
			return InteractionResult.FAIL;
		}
		fire(server, player, player.getEyePosition(), player.getLookAngle());
		player.getCooldowns().addCooldown(stack, 10);
		return InteractionResult.SUCCESS;
	}

	/** Returns how many blocks were broken. */
	public static int fire(ServerLevel level, Player player, Vec3 from, Vec3 direction) {
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.6F, 2.0F);
		int broken = 0;
		BlockPos last = null;
		Vec3 at = from;
		for (int step = 0; step < RANGE * 4 && broken < BLOCKS; step++) {
			at = from.add(direction.scale(step * 0.25));
			BlockPos pos = BlockPos.containing(at);
			if (step % 4 == 0) {
				level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 1, 0, 0, 0, 0);
			}
			if (pos.equals(last)) {
				continue;
			}
			last = pos;
			if (!level.isLoaded(pos)) {
				break;
			}
			BlockState state = level.getBlockState(pos);
			if (state.isAir()) {
				continue;
			}
			float hardness = state.getDestroySpeed(level, pos);
			if (!state.getFluidState().isEmpty() || state.hasBlockEntity() || hardness < 0 || hardness > HARDEST || !mayBreak(level, player, pos, state)) {
				break;
			}
			level.levelEvent(2001, pos, Block.getId(state));
			Block.dropResources(state, level, pos, null, player, ItemStack.EMPTY);
			level.removeBlock(pos, false);
			broken++;
		}
		return broken;
	}

	/** Spawn protection, the world border and claimed land, asked the way breaking by hand asks. */
	private static boolean mayBreak(ServerLevel level, Player player, BlockPos pos, BlockState state) {
		return level.mayInteract(player, pos)
			&& !(player instanceof ServerPlayer server && player.blockActionRestricted(level, pos, server.gameMode.getGameModeForPlayer()))
			&& PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(level, player, pos, state, null);
	}
}

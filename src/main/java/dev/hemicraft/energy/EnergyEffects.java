package dev.hemicraft.energy;

import dev.hemicraft.core.config.CommonConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;

/** World effects of energy accidents, following the server config (docs/design/energy.md §2). */
public final class EnergyEffects {
	private EnergyEffects() {
	}

	/** A packet above the machine's tier arrived at {@code pos}. */
	public static void overvoltage(Level level, BlockPos pos) {
		if (!(level instanceof ServerLevel server) || level.getBlockState(pos).isAir()) {
			return;
		}
		CommonConfig.Energy config = CommonConfig.get().energy;
		switch (config.overvoltage) {
			case IGNORE -> {
			}
			case SWITCH_OFF -> {
				if (server.getGameTime() % 20 == 0) {
					server.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 4, 0.2, 0.0, 0.2, 0.01);
				}
			}
			case BURN_OUT -> {
				server.destroyBlock(pos, true);
				server.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0.02);
			}
			case EXPLODE -> {
				server.removeBlock(pos, false);
				if (config.explosionPower > 0) {
					// MOB interaction: block damage follows the mobGriefing game rule, like IC2 explosions on servers
					server.explode(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, config.explosionPower, Level.ExplosionInteraction.MOB);
				} else {
					server.playSound(null, pos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 1.0F, 1.2F);
					server.sendParticles(ParticleTypes.EXPLOSION, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 1, 0, 0, 0, 0);
				}
			}
		}
	}
}

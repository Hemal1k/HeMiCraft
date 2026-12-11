package dev.hemicraft.core;

import java.util.Optional;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import org.jspecify.annotations.Nullable;

/**
 * Block sounds since 26.4: the sound events of a block live in the data-driven block sound set registry, not in
 * {@code SoundEvents} constants.
 */
public final class BlockSounds {
	private BlockSounds() {
	}

	/** The sound set behind a key, or the silent one when the registry has none. */
	public static BlockSoundSet get(LevelReader level, ResourceKey<BlockSoundSet> key) {
		return level.registryAccess().get(key).map(Holder::value).orElse(BlockSoundSet.EMPTY);
	}

	/** Plays one sound of a sound set at a block, for everyone but {@code except}. */
	public static void play(Level level, @Nullable Entity except, BlockPos pos, ResourceKey<BlockSoundSet> key,
		Function<BlockSoundSet, Optional<Holder<SoundEvent>>> sound, float volume, float pitch) {
		sound.apply(get(level, key)).ifPresent(event -> level.playSound(except, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, event,
			SoundSource.BLOCKS, volume, pitch));
	}
}

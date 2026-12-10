package dev.hemicraft.core;

import com.mojang.authlib.GameProfile;
import dev.hemicraft.HeMiCraft;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jspecify.annotations.Nullable;

/**
 * Machines may change only the land their owner may change (ADR-0056). They ask the way Fabric asks when a player
 * breaks a block, which is what mods with claimed land listen to; spawn protection and the world border count too.
 * Machines nobody placed by hand (and those placed before 1.12) have no owner and are not limited.
 */
public final class Protection {
	private static final AttachmentType<NameAndId> OWNER = AttachmentRegistry.createPersistent(HeMiCraft.id("owner"), NameAndId.CODEC);
	private static boolean asking;

	private Protection() {
	}

	/** Loads the attachment type, so that saved owners are known. */
	public static void init() {
	}

	/** Remembers who placed the block at {@code pos}. */
	public static void placed(Level level, BlockPos pos, @Nullable LivingEntity by) {
		BlockEntity entity = level.getBlockEntity(pos);
		if (!level.isClientSide() && by instanceof Player player && entity != null) {
			entity.setAttached(OWNER, new NameAndId(player.getGameProfile()));
		}
	}

	/** The stand-in for the owner of {@code machine}, or for nobody in particular. */
	public static FakePlayer player(ServerLevel level, BlockEntity machine) {
		NameAndId owner = machine.getAttached(OWNER);
		return owner == null ? FakePlayer.get(level) : FakePlayer.get(level, new GameProfile(owner.id(), owner.name()));
	}

	/** Whether the owner of {@code machine} may click {@code pos}: spawn protection and the world border. */
	public static boolean mayTouch(ServerLevel level, BlockEntity machine, BlockPos pos) {
		return !machine.hasAttached(OWNER) || level.mayInteract(player(level, machine), pos);
	}

	/** Whether {@code machine} may break, place or move the block at {@code pos}. */
	public static boolean mayChange(ServerLevel level, @Nullable BlockEntity machine, BlockPos pos) {
		if (machine == null || !machine.hasAttached(OWNER)) {
			return true;
		}
		FakePlayer player = player(level, machine);
		if (!level.mayInteract(player, pos)) {
			return false;
		}
		asking = true;
		try {
			return PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(level, player, pos, level.getBlockState(pos), level.getBlockEntity(pos));
		} finally {
			asking = false;
		}
	}

	/** True while a machine only asks: nothing is being broken, so listeners must not do anything. */
	public static boolean asking() {
		return asking;
	}
}

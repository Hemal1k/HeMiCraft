package dev.hemicraft.guide;

import com.mojang.serialization.Codec;
import dev.hemicraft.HeMiCraft;
import dev.hemicraft.core.config.CommonConfig;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.ItemStack;

/** Every player gets one manual, the first time they enter a world. */
public final class FirstManual {
	private static final AttachmentType<Boolean> GIVEN = AttachmentRegistry.create(HeMiCraft.id("manual_given"),
		builder -> builder.persistent(Codec.BOOL).copyOnDeath());

	private FirstManual() {
	}

	public static void init() {
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			if (CommonConfig.get().gameplay.manualForNewPlayers) {
				give(handler.player);
			}
		});
	}

	public static void give(ServerPlayer player) {
		if (!player.hasAttached(GIVEN)) {
			player.setAttached(GIVEN, true);
			player.getInventory().placeItemBackInInventory(new ItemStack(GuideContent.MANUAL), Prediction.SERVER_ONLY);
		}
	}
}

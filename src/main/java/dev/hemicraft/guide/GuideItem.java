package dev.hemicraft.guide;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Opens the manual screen on the client; the server has nothing to do. */
public class GuideItem extends Item {
	/** Set by the client entrypoint; a no-op on a dedicated server. */
	private static Runnable opener = () -> {
	};

	public GuideItem(Properties properties) {
		super(properties);
	}

	public static void setOpener(Runnable open) {
		opener = open;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide()) {
			opener.run();
		}
		return InteractionResult.SUCCESS;
	}
}

package dev.hemicraft.redstone.part;

import dev.hemicraft.core.Protection;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.world.level.block.Block;

/**
 * Breaking a part host removes only the part under the crosshair (ADR-0005). The vanilla break is cancelled; the host
 * itself goes away with its last part.
 */
public final class PartBreaking {
	private PartBreaking() {
	}

	public static void init() {
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> {
			if (Protection.asking() || !(blockEntity instanceof PartHostBlockEntity host)) {
				return true;
			}
			int slot = host.pick(player);
			if (slot < 0) {
				return true;
			}
			level.levelEvent(player, 2001, pos, Block.getId(state));
			host.removePart(slot, !player.isCreative());
			return false;
		});
	}
}

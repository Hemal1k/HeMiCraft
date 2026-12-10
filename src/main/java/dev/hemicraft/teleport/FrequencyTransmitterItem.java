package dev.hemicraft.teleport;

import dev.hemicraft.HeMiCraft;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Links teleporters (ADR-0025): use it on a teleporter to remember it, then on a second one to link both ways.
 * Sneak + use in the air forgets the stored teleporter.
 */
public class FrequencyTransmitterItem extends Item {
	public static final String STORED = "message." + HeMiCraft.MOD_ID + ".transmitter.stored";
	public static final String LINKED = "message." + HeMiCraft.MOD_ID + ".transmitter.linked";
	public static final String CLEARED = "message." + HeMiCraft.MOD_ID + ".transmitter.cleared";
	private static final String TAG = "teleporter";

	public FrequencyTransmitterItem(Properties properties) {
		super(properties);
	}

	public static Optional<BlockPos> stored(ItemStack stack) {
		return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getLong(TAG).map(BlockPos::of);
	}

	public static void store(ItemStack stack, BlockPos pos) {
		CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putLong(TAG, pos.asLong()));
	}

	private static void clear(ItemStack stack) {
		CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(TAG));
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		if (!(level.getBlockEntity(pos) instanceof TeleporterBlockEntity teleporter)) {
			return InteractionResult.PASS;
		}
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		ItemStack stack = context.getItemInHand();
		Optional<BlockPos> stored = stored(stack);
		if (stored.isPresent() && !stored.get().equals(pos)
			&& level.getBlockEntity(stored.get()) instanceof TeleporterBlockEntity other) {
			BlockPos first = stored.get();
			teleporter.setTarget(first);
			other.setTarget(pos);
			clear(stack);
			message(context.getPlayer(), Component.translatable(LINKED, first.getX(), first.getY(), first.getZ(),
				pos.getX(), pos.getY(), pos.getZ()));
		} else {
			store(stack, pos);
			message(context.getPlayer(), Component.translatable(STORED, pos.getX(), pos.getY(), pos.getZ()));
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!player.isShiftKeyDown() || stored(stack).isEmpty()) {
			return InteractionResult.PASS;
		}
		if (!level.isClientSide()) {
			clear(stack);
			message(player, Component.translatable(CLEARED));
		}
		return InteractionResult.SUCCESS;
	}

	private static void message(@Nullable Player player, Component text) {
		if (player != null) {
			player.sendOverlayMessage(text.copy().withStyle(ChatFormatting.AQUA));
		}
	}
}

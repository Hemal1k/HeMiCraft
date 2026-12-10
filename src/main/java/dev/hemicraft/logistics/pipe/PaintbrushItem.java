package dev.hemicraft.logistics.pipe;

import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.InteractionResult;
import dev.hemicraft.machine.MachineBlockEntity;
import dev.hemicraft.core.item.CreativeStacks;
import dev.hemicraft.logistics.LogisticsContent;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Paintbrush (ADR-0034). Crafted with a dye it paints item pipes in that colour; a painted pipe only connects to
 * unpainted pipes and pipes of the same colour, so parallel lines stay apart. A clean brush washes the paint off. Each
 * painted pipe uses one stroke; when the paint runs out the brush is clean again.
 */
public class PaintbrushItem extends Item implements CreativeStacks {
	/** Pipes one dip in dye paints. */
	public static final int STROKES = 64;
	public static final String CHANNEL = "message.hemicraft.control_channel";
	public static final String ANY_CHANNEL = "message.hemicraft.control_channel.any";

	public PaintbrushItem(Properties properties) {
		super(properties);
	}

	public static @Nullable DyeColor color(ItemStack stack) {
		return stack.get(LogisticsContent.PIPE_COLOR);
	}

	public static ItemStack colored(DyeColor color) {
		ItemStack stack = new ItemStack(LogisticsContent.PAINTBRUSH);
		stack.set(LogisticsContent.PIPE_COLOR, color);
		return stack;
	}

	/** Uses one stroke of paint; a brush that runs dry is clean again. */
	public static void wear(ItemStack stack, Player player) {
		if (player.getAbilities().instabuild || color(stack) == null) {
			return;
		}
		int damage = stack.getDamageValue() + 1;
		if (damage >= stack.getMaxDamage()) {
			stack.remove(LogisticsContent.PIPE_COLOR);
			stack.setDamageValue(0);
		} else {
			stack.setDamageValue(damage);
		}
	}

	/** On a machine the colour picks the control channel it listens to; a clean brush makes it hear any signal. */
	@Override
	public InteractionResult useOn(UseOnContext context) {
		if (!(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof MachineBlockEntity machine)) {
			return InteractionResult.PASS;
		}
		DyeColor color = color(context.getItemInHand());
		if (!context.getLevel().isClientSide()) {
			machine.setControlChannel(color == null ? -1 : color.ordinal());
			if (context.getPlayer() != null) {
				context.getPlayer().sendOverlayMessage(channelText(machine.controlChannel()));
			}
		}
		return InteractionResult.SUCCESS;
	}

	/** "Listens to channel Red" or "Listens to any signal". */
	public static Component channelText(int channel) {
		return channel < 0 ? Component.translatable(ANY_CHANNEL)
			: Component.translatable(CHANNEL, Component.translatable("color.minecraft." + DyeColor.values()[channel].getName()));
	}

	@Override
	public Component getName(ItemStack stack) {
		DyeColor color = color(stack);
		return color == null ? super.getName(stack)
			: Component.translatable(getDescriptionId() + ".colored", Component.translatable("color.minecraft." + color.getName()));
	}

	@Override
	public boolean isBarVisible(ItemStack stack) {
		return color(stack) != null && super.isBarVisible(stack);
	}

	@Override
	public List<ItemStack> creativeStacks() {
		List<ItemStack> stacks = new ArrayList<>();
		stacks.add(new ItemStack(this));
		for (DyeColor color : DyeColor.values()) {
			stacks.add(colored(color));
		}
		return stacks;
	}
}

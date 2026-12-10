package dev.hemicraft.logistics.terminal;

import dev.hemicraft.HeMiCraft;
import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.tools.ElectricToolItem;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** Opens a storage terminal from up to {@value #RANGE} blocks away (ADR-0063). Use it on a terminal to link it. */
public final class WirelessTerminalItem extends ElectricToolItem {
	public static final int RANGE = 64;
	public static final long OPEN_COST = 100;
	/** EU each second while open. */
	public static final long COST_PER_SECOND = 20;
	public static final String LINKED = "message." + HeMiCraft.MOD_ID + ".wireless_terminal.linked";
	public static final String NOT_LINKED = "message." + HeMiCraft.MOD_ID + ".wireless_terminal.not_linked";
	public static final String OUT_OF_RANGE = "message." + HeMiCraft.MOD_ID + ".wireless_terminal.out_of_range";
	public static final String EMPTY = "message." + HeMiCraft.MOD_ID + ".wireless_terminal.empty";
	public static final String LINK_TOOLTIP = "tooltip." + HeMiCraft.MOD_ID + ".wireless_terminal.link";

	public WirelessTerminalItem(Item.Properties properties) {
		super(EnergyTier.MV, 100_000, OPEN_COST, properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		if (!(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof TerminalBlockEntity)) {
			return InteractionResult.PASS;
		}
		if (!context.getLevel().isClientSide() && context.getPlayer() != null) {
			context.getItemInHand().set(TerminalContent.LINK, GlobalPos.of(context.getLevel().dimension(), context.getClickedPos()));
			context.getPlayer().sendOverlayMessage(Component.translatable(LINKED).withStyle(ChatFormatting.GREEN));
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!(level instanceof ServerLevel server)) {
			return InteractionResult.SUCCESS;
		}
		TerminalBlockEntity terminal = terminal(server, player, stack);
		if (terminal == null) {
			player.sendOverlayMessage(Component.translatable(stack.has(TerminalContent.LINK) ? OUT_OF_RANGE : NOT_LINKED).withStyle(ChatFormatting.RED));
			return InteractionResult.FAIL;
		}
		if (!use(stack, player, OPEN_COST)) {
			player.sendOverlayMessage(Component.translatable(EMPTY).withStyle(ChatFormatting.RED));
			return InteractionResult.FAIL;
		}
		player.openMenu(new SimpleMenuProvider((id, inventory, opener) -> new TerminalMenu(id, inventory, terminal, stack), terminal.getDisplayName()));
		return InteractionResult.SUCCESS;
	}

	/** The linked terminal, if it is loaded and within reach of {@code player}. */
	static TerminalBlockEntity terminal(ServerLevel level, Player player, ItemStack stack) {
		GlobalPos link = stack.get(TerminalContent.LINK);
		if (link == null || link.dimension() != level.dimension() || !level.isLoaded(link.pos())
			|| link.pos().distToCenterSqr(player.position()) > RANGE * RANGE) {
			return null;
		}
		return level.getBlockEntity(link.pos()) instanceof TerminalBlockEntity terminal ? terminal : null;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
		super.appendHoverText(stack, context, display, tooltip, flag);
		GlobalPos link = stack.get(TerminalContent.LINK);
		if (link != null) {
			tooltip.accept(Component.translatable(LINK_TOOLTIP, link.pos().getX(), link.pos().getY(), link.pos().getZ()).withStyle(ChatFormatting.GRAY));
		}
	}
}

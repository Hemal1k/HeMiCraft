package dev.hemicraft.core.item;

import dev.hemicraft.HeMiCraft;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** An item that is no longer made but keeps working in old worlds; its tooltip names what replaced it. */
public class LegacyItem extends Item {
	public static final String TOOLTIP = "tooltip." + HeMiCraft.MOD_ID + ".legacy";
	private final String replacement;

	public LegacyItem(Properties properties, String replacement) {
		super(properties);
		this.replacement = replacement;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
		tooltip.accept(Component.translatable(TOOLTIP, Component.translatable(replacement)).withStyle(ChatFormatting.GRAY));
	}
}

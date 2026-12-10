package dev.hemicraft.tools;

import dev.hemicraft.HeMiCraft;
import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.energy.EnergyText;
import dev.hemicraft.energy.generator.PassiveGeneratorBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** Wind meter (IC2): tells what a wind mill would make where the player stands, or on the clicked face. */
public class WindMeterItem extends ElectricToolItem {
	public static final String READING = "message." + HeMiCraft.MOD_ID + ".wind_meter.reading";
	public static final String EMPTY = "message." + HeMiCraft.MOD_ID + ".wind_meter.empty";

	public WindMeterItem(Item.Properties properties) {
		super(EnergyTier.LV, 10_000, 50, properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		return measure(level, player, player.getItemInHand(hand), player.blockPosition());
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		return context.getPlayer() == null ? InteractionResult.PASS
			: measure(context.getLevel(), context.getPlayer(), context.getItemInHand(), context.getClickedPos().relative(context.getClickedFace()));
	}

	private InteractionResult measure(Level level, Player player, ItemStack stack, BlockPos at) {
		if (!(level instanceof ServerLevel server)) {
			return InteractionResult.SUCCESS;
		}
		if (!use(stack, player, cost())) {
			player.sendOverlayMessage(Component.translatable(EMPTY).withStyle(ChatFormatting.RED));
			return InteractionResult.FAIL;
		}
		long milli = PassiveGeneratorBlockEntity.wind(server, at);
		player.sendOverlayMessage(Component.translatable(READING, at.getY(), EnergyText.rate((int) (milli / 100))).withStyle(ChatFormatting.AQUA));
		return InteractionResult.SUCCESS;
	}
}

package dev.hemicraft.processing;

import dev.hemicraft.HeMiCraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootTable;

/** Opens into one random item from the {@code hemicraft:gameplay/scrap_box} loot table (data-driven). */
public class ScrapBoxItem extends Item {
	public static final ResourceKey<LootTable> LOOT_TABLE = ResourceKey.create(Registries.LOOT_TABLE,
		HeMiCraft.id("gameplay/scrap_box"));

	public ScrapBoxItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level instanceof ServerLevel serverLevel) {
			ItemStack box = player.getItemInHand(hand);
			player.dropFromGiftLootTable(serverLevel, LOOT_TABLE,
				(l, stack) -> player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY));
			box.consume(1, player);
			level.playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.4F, 0.8F);
		}
		return InteractionResult.SUCCESS;
	}
}

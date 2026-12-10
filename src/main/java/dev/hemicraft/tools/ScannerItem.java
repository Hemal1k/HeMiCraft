package dev.hemicraft.tools;

import dev.hemicraft.HeMiCraft;
import dev.hemicraft.api.energy.EnergyTier;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.world.item.Item;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Ore density scanner: right click counts the ore blocks ({@code c:ores}) in a square column from the player's feet
 * down to the bottom of the world and lists the most common ones (ADR-0020).
 */
public class ScannerItem extends ElectricToolItem {
	public static final String FOUND = "message." + HeMiCraft.MOD_ID + ".scanner.found";
	public static final String NONE = "message." + HeMiCraft.MOD_ID + ".scanner.none";
	public static final String ENTRY = "message." + HeMiCraft.MOD_ID + ".scanner.entry";
	public static final String EMPTY = "message." + HeMiCraft.MOD_ID + ".scanner.empty";
	private static final int LISTED = 5;
	private final int radius;

	public ScannerItem(EnergyTier tier, long capacity, long cost, int radius, Item.Properties properties) {
		super(tier, capacity, cost, properties);
		this.radius = radius;
	}

	public int radius() {
		return radius;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (!use(stack, player, cost())) {
			player.sendOverlayMessage(Component.translatable(EMPTY).withStyle(ChatFormatting.RED));
			return InteractionResult.FAIL;
		}
		Map<Block, Integer> ores = scan(level, player.blockPosition(), radius);
		int total = ores.values().stream().mapToInt(Integer::intValue).sum();
		int size = radius * 2 + 1;
		if (total == 0) {
			player.sendSystemMessage(Component.translatable(NONE, size, size));
		} else {
			player.sendSystemMessage(Component.translatable(FOUND, total, size, size).withStyle(ChatFormatting.GOLD));
			ores.entrySet().stream().sorted(Map.Entry.<Block, Integer>comparingByValue(Comparator.reverseOrder())).limit(LISTED)
				.forEach(e -> player.sendSystemMessage(Component.translatable(ENTRY, e.getValue(), e.getKey().getName())));
		}
		return InteractionResult.SUCCESS;
	}

	/** Ore blocks by kind in the column of half-width {@code radius} under {@code origin}. */
	public static Map<Block, Integer> scan(Level level, BlockPos origin, int radius) {
		Map<Block, Integer> ores = new LinkedHashMap<>();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int x = -radius; x <= radius; x++) {
			for (int z = -radius; z <= radius; z++) {
				for (int y = origin.getY(); y >= level.getMinY(); y--) {
					BlockState state = level.getBlockState(pos.set(origin.getX() + x, y, origin.getZ() + z));
					if (state.is(ConventionalBlockTags.ORES)) {
						ores.merge(state.getBlock(), 1, Integer::sum);
					}
				}
			}
		}
		return ores;
	}
}

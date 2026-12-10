package dev.hemicraft.backpack;

import dev.hemicraft.energy.item.ElectricItem;
import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.tools.EnergyPackItem;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * A backpack (ADR-0038). Opens with a click or the backpack key, works from the inventory or worn on the back, and empties
 * itself into an inventory or item pipe when used on it while sneaking. Its modules run on its charge.
 */
public class BackpackItem extends Item implements ElectricItem {
	private final BackpackTier tier;

	public BackpackItem(BackpackTier tier, Item.Properties properties) {
		super(EnergyPackItem.backItem(properties, tier.id).component(DataComponents.CONTAINER, ItemContainerContents.EMPTY));
		this.tier = tier;
	}

	public BackpackTier backpackTier() {
		return tier;
	}

	@Override
	public EnergyTier tier() {
		return tier.energy;
	}

	@Override
	public long capacity() {
		return tier.capacity;
	}

	@Override
	public boolean canFitInsideContainerItems() {
		return false;
	}

	/** Opens the worn backpack, or else the first one in the inventory. */
	public static void openCarried(Player player) {
		ItemStack worn = player.getItemBySlot(EquipmentSlot.CHEST);
		if (worn.getItem() instanceof BackpackItem) {
			open(player, worn);
			return;
		}
		Inventory inventory = player.getInventory();
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			if (inventory.getItem(slot).getItem() instanceof BackpackItem) {
				open(player, inventory.getItem(slot));
				return;
			}
		}
	}

	public static void open(Player player, ItemStack stack) {
		BackpackTier tier = ((BackpackItem) stack.getItem()).tier;
		player.openMenu(new SimpleMenuProvider(
			(id, inventory, opener) -> new BackpackMenu(tier, id, inventory, BackpackContainer.of(stack, opener)), stack.getHoverName()));
		player.level().playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.6F, 1.0F);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!level.isClientSide()) {
			open(player, player.getItemInHand(hand));
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Player player = context.getPlayer();
		if (player == null || !player.isSecondaryUseActive()) {
			return InteractionResult.PASS;
		}
		Storage<ItemVariant> target = ItemStorage.SIDED.find(context.getLevel(), context.getClickedPos(), context.getClickedFace());
		if (target == null || !target.supportsInsertion()) {
			return InteractionResult.PASS;
		}
		if (!context.getLevel().isClientSide() && empty(BackpackContainer.of(context.getItemInHand(), player), target)) {
			context.getLevel().playSound(null, context.getClickedPos(), SoundEvents.BUNDLE_DROP_CONTENTS, SoundSource.PLAYERS, 0.8F, 1.0F);
		}
		return InteractionResult.SUCCESS;
	}

	/** Moves as much of the storage as fits into {@code target}; returns whether anything moved. */
	public static boolean empty(BackpackContainer contents, Storage<ItemVariant> target) {
		boolean any = false;
		for (int slot = BackpackContainer.STORAGE; slot < contents.getContainerSize(); slot++) {
			ItemStack stack = contents.getItem(slot);
			if (stack.isEmpty()) {
				continue;
			}
			try (Transaction transaction = Transaction.openOuter()) {
				int moved = (int) target.insert(ItemVariant.of(stack), stack.getCount(), transaction);
				transaction.commit();
				contents.removeItem(slot, moved);
				any |= moved > 0;
			}
		}
		return any;
	}

	@Override
	public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, @Nullable EquipmentSlot slot) {
		if (entity instanceof Player player && level.getGameTime() % BackpackModules.INTERVAL == 0 && getStoredEnergy(stack) > 0) {
			BackpackModules.run(stack, this, level, player);
		}
	}

	/** Dropped backpacks give their contents back when they are destroyed. */
	@Override
	public void onDestroyed(ItemEntity entity) {
		ItemContainerContents contents = entity.getItem().set(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
		if (contents != null) {
			net.minecraft.world.item.ItemUtils.onContainerDestroyed(entity, contents.nonEmptyItemCopyStream());
		}
	}

	@Override
	public boolean isBarVisible(ItemStack stack) {
		return true;
	}

	@Override
	public int getBarWidth(ItemStack stack) {
		return energyBarWidth(stack);
	}

	@Override
	public int getBarColor(ItemStack stack) {
		return energyBarColor(stack);
	}
}

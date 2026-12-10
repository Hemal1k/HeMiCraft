package dev.hemicraft.automation;

import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

/** Item output of the automation blocks: into the inventory or pipe behind them, else dropped out of the back. */
final class Output {
	private Output() {
	}

	static void toBack(ServerLevel level, BlockPos pos, Direction facing, ItemStack stack) {
		Direction back = facing.getOpposite();
		Storage<ItemVariant> target = ItemStorage.SIDED.find(level, pos.relative(back), facing);
		if (target != null && !stack.isEmpty()) {
			try (Transaction transaction = Transaction.openOuter()) {
				long moved = target.insert(ItemVariant.of(stack), stack.getCount(), transaction);
				transaction.commit();
				stack = stack.copyWithCount(stack.getCount() - (int) moved);
			}
		}
		if (!stack.isEmpty()) {
			double x = pos.getX() + 0.5 + back.getStepX() * 0.7;
			double y = pos.getY() + 0.5 + back.getStepY() * 0.7 - 0.125;
			double z = pos.getZ() + 0.5 + back.getStepZ() * 0.7;
			ItemEntity item = new ItemEntity(level, x, y, z, stack, back.getStepX() * 0.1, back.getStepY() * 0.1, back.getStepZ() * 0.1);
			item.setDefaultPickUpDelay();
			level.addFreshEntity(item);
		}
	}
}

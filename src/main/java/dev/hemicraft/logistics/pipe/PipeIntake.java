package dev.hemicraft.logistics.pipe;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.base.InsertionOnlyStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.fabricmc.fabric.api.transfer.v1.transaction.base.SnapshotParticipant;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/**
 * One side of an item pipe as a storage that only takes items (ADR-0036): hoppers, drills, block breakers, ejector upgrades
 * and other mods put items into a pipe through it.
 */
final class PipeIntake extends SnapshotParticipant<Integer> implements InsertionOnlyStorage<ItemVariant> {
	private final PipeBlockEntity pipe;
	private final Direction side;
	private final List<ItemStack> pending = new ArrayList<>();

	PipeIntake(PipeBlockEntity pipe, Direction side) {
		this.pipe = pipe;
		this.side = side;
	}

	@Override
	public long insert(ItemVariant variant, long maxAmount, TransactionContext transaction) {
		if (variant.isBlank() || maxAmount <= 0 || pipe.items().size() + pending.size() >= PipeBlockEntity.MAX_ITEMS || !pipe.takesFrom(side)
				|| !(pipe.getLevel() instanceof ServerLevel level)) {
			return 0;
		}
		int waiting = 0;
		for (ItemStack stack : pending) {
			waiting += variant.matches(stack) ? stack.getCount() : 0;
		}
		long wanted = Math.min(maxAmount, variant.getItem().getDefaultMaxStackSize());
		int amount = (int) (PipeRoom.find(level, pipe, side, variant, wanted + waiting, transaction) - waiting);
		if (amount <= 0) {
			return 0;
		}
		updateSnapshots(transaction);
		pending.add(variant.toStack(amount));
		return amount;
	}

	@Override
	protected Integer createSnapshot() {
		return pending.size();
	}

	@Override
	protected void readSnapshot(Integer size) {
		pending.subList(size, pending.size()).clear();
	}

	@Override
	protected void onFinalCommit() {
		if (pipe.getLevel() instanceof ServerLevel level) {
			for (ItemStack stack : pending) {
				pipe.receive(level, new TravellingItem(stack, side, null, 0.0F, PipeType.EXTRACT_SPEED));
			}
		}
		pending.clear();
	}
}

package dev.hemicraft.machine;

import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.item.ContainerStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import team.reborn.energy.api.EnergyStorage;

/** Charging and draining energy items (any Team Reborn energy item, ours or another mod's) in a machine slot. */
public final class ItemEnergy {
	private ItemEnergy() {
	}

	public static boolean isEnergyItem(ItemStack stack) {
		return !stack.isEmpty() && EnergyStorage.ITEM.find(stack, ContainerItemContext.withConstant(stack)) != null;
	}

	/** A fully charged energy item (or not an energy item at all), so automation may pull it out of a charge slot. */
	public static boolean isFull(ItemStack stack) {
		EnergyStorage storage = EnergyStorage.ITEM.find(stack, ContainerItemContext.withConstant(stack));
		return storage == null || storage.getAmount() >= storage.getCapacity();
	}

	/** An empty energy item (or not an energy item at all), so automation may pull it out of a discharge slot. */
	public static boolean isDrained(ItemStack stack) {
		EnergyStorage storage = EnergyStorage.ITEM.find(stack, ContainerItemContext.withConstant(stack));
		return storage == null || storage.getAmount() <= 0;
	}

	/** Moves up to {@code rate} EU from the buffer into the item in {@code slot}; returns the amount moved. */
	public static long charge(Container container, int slot, EnergyBuffer buffer, long rate) {
		if (container.getItem(slot).isEmpty() || buffer.stored() <= 0 || Transaction.isOpen()) {
			return 0;
		}
		EnergyStorage item = find(container, slot);
		if (item == null || !item.supportsInsertion()) {
			return 0;
		}
		try (Transaction transaction = Transaction.openOuter()) {
			long inserted = item.insert(Math.min(rate, buffer.stored()), transaction);
			if (inserted > 0) {
				transaction.commit();
				buffer.take(inserted);
			}
			return inserted;
		}
	}

	/** Moves up to {@code rate} EU from the item in {@code slot} into the buffer; returns the amount moved. */
	public static long discharge(Container container, int slot, EnergyBuffer buffer, long rate) {
		long room = buffer.capacity() - buffer.stored();
		if (container.getItem(slot).isEmpty() || room <= 0 || Transaction.isOpen()) {
			return 0;
		}
		EnergyStorage item = find(container, slot);
		if (item == null || !item.supportsExtraction()) {
			return 0;
		}
		try (Transaction transaction = Transaction.openOuter()) {
			long extracted = item.extract(Math.min(rate, room), transaction);
			if (extracted > 0) {
				transaction.commit();
				buffer.generate(extracted);
			}
			return extracted;
		}
	}

	private static EnergyStorage find(Container container, int slot) {
		ContainerItemContext context = ContainerItemContext.ofSingleSlot(ContainerStorage.of(container, null).getSlot(slot));
		return EnergyStorage.ITEM.find(container.getItem(slot), context);
	}
}

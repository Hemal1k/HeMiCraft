package dev.hemicraft.logistics.terminal;

import org.jspecify.annotations.Nullable;
import dev.hemicraft.logistics.crafting.AutoCrafterBlockEntity;
import dev.hemicraft.core.Protection;
import dev.hemicraft.logistics.pipe.ItemPipeBlock;
import dev.hemicraft.logistics.storage.BulkCrateBlockEntity;
import dev.hemicraft.materials.HCTags;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.transfer.v1.item.ContainerStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Everything a terminal reaches (ADR-0061): chests and crates next to it, or at the end of the item pipes next to it, and those
 * that touch one of these.
 */
final class TerminalNetwork {
	static final int MOST_STORES = 256;
	private static final int MOST_PIPES = 2048;

	private record Store(BlockEntity entity, Storage<ItemVariant> storage) {
		boolean has(ItemVariant variant) {
			for (StorageView<ItemVariant> view : storage.nonEmptyViews()) {
				if (view.getResource().equals(variant)) {
					return true;
				}
			}
			return false;
		}

		/** An empty bulk crate, which would take nothing else from then on. */
		boolean undecided() {
			return entity instanceof BulkCrateBlockEntity crate && crate.storage.amount == 0;
		}
	}

	private final List<Store> stores = new ArrayList<>();
	/** Auto crafters next to the terminal, a pipe or a store, which make things on request (ADR-0069). */
	private final List<AutoCrafterBlockEntity> crafters = new ArrayList<>();
	private final Set<BlockPos> crafterSeen = new HashSet<>();
	private final ServerLevel level;

	TerminalNetwork(ServerLevel level, BlockEntity terminal) {
		this.level = level;
		Set<BlockPos> seen = new HashSet<>();
		Queue<BlockPos> pipes = new ArrayDeque<>();
		Queue<BlockPos> boxes = new ArrayDeque<>();
		seen.add(terminal.getBlockPos());
		for (Direction side : Direction.values()) {
			BlockPos pos = terminal.getBlockPos().relative(side);
			if (level.isLoaded(pos) && level.getBlockState(pos).getBlock() instanceof ItemPipeBlock
				&& level.getBlockState(pos).getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side.getOpposite()))) {
				pipes.add(pos);
				seen.add(pos);
			} else {
				box(level, pos, seen, boxes);
				crafter(level, terminal, pos);
			}
		}
		for (int i = 0; i < MOST_PIPES && !pipes.isEmpty(); i++) {
			BlockPos pipe = pipes.remove();
			BlockState state = level.getBlockState(pipe);
			for (Direction side : Direction.values()) {
				BlockPos pos = pipe.relative(side);
				if (!state.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side)) || !level.isLoaded(pos)) {
					continue;
				}
				if (!(level.getBlockState(pos).getBlock() instanceof ItemPipeBlock)) {
					box(level, pos, seen, boxes);
					crafter(level, terminal, pos);
				} else if (seen.add(pos)) {
					pipes.add(pos);
				}
			}
		}
		while (stores.size() < MOST_STORES && !boxes.isEmpty()) {
			BlockPos pos = boxes.remove();
			BlockEntity entity = level.getBlockEntity(pos);
			Storage<ItemVariant> storage = entity == null || !Protection.mayChange(level, terminal, pos) ? null : storage(level, entity);
			if (storage == null) {
				continue;
			}
			stores.add(new Store(entity, storage));
			for (Direction side : Direction.values()) {
				box(level, pos.relative(side), seen, boxes);
				crafter(level, terminal, pos.relative(side));
			}
		}
	}

	private static void box(ServerLevel level, BlockPos pos, Set<BlockPos> seen, Queue<BlockPos> boxes) {
		if (level.isLoaded(pos) && level.getBlockState(pos).is(HCTags.TERMINAL_STORAGE) && seen.add(pos)) {
			boxes.add(pos);
		}
	}

	/** From above, so that shulker boxes refuse each other. Both halves of a large chest count on their own. Locked chests and treasure nobody has found yet are left alone. */
	private static Storage<ItemVariant> storage(ServerLevel level, BlockEntity entity) {
		if (entity instanceof BaseContainerBlockEntity box && box.isLocked()
			|| entity instanceof RandomizableContainer treasure && treasure.getLootTable() != null) {
			return null;
		}
		return entity instanceof Container container ? ContainerStorage.of(container, Direction.UP)
			: ItemStorage.SIDED.find(level, entity.getBlockPos(), entity.getBlockState(), entity, null);
	}

	private void crafter(ServerLevel level, BlockEntity terminal, BlockPos pos) {
		if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof AutoCrafterBlockEntity crafter && crafterSeen.add(pos)
				&& Protection.mayChange(level, terminal, pos)) {
			crafters.add(crafter);
		}
	}

	List<AutoCrafterBlockEntity> crafters() {
		return crafters;
	}

	/** A crafter whose pattern makes this, or null. */
	@Nullable AutoCrafterBlockEntity crafterFor(ItemVariant variant) {
		for (AutoCrafterBlockEntity crafter : crafters) {
			AutoCrafterBlockEntity.Pattern pattern = crafter.isRemoved() ? null : crafter.pattern(level);
			if (pattern != null && variant.matches(pattern.result())) {
				return crafter;
			}
		}
		return null;
	}

	/** What the crafters can make. */
	Set<ItemVariant> craftable() {
		Set<ItemVariant> craftable = new HashSet<>();
		for (AutoCrafterBlockEntity crafter : crafters) {
			AutoCrafterBlockEntity.Pattern pattern = crafter.isRemoved() ? null : crafter.pattern(level);
			if (pattern != null && !pattern.result().isEmpty()) {
				craftable.add(ItemVariant.of(pattern.result()));
			}
		}
		return craftable;
	}

	/** Takes all of these or nothing. */
	boolean takeAll(Map<ItemVariant, Integer> wanted) {
		try (Transaction transaction = Transaction.openOuter()) {
			for (Map.Entry<ItemVariant, Integer> entry : wanted.entrySet()) {
				long taken = 0;
				for (Store store : stores) {
					if (taken < entry.getValue() && !store.entity.isRemoved()) {
						taken += store.storage.extract(entry.getKey(), entry.getValue() - taken, transaction);
					}
				}
				if (taken < entry.getValue()) {
					return false;
				}
			}
			transaction.commit();
			return true;
		}
	}

	int size() {
		return stores.size();
	}

	Map<ItemVariant, Long> contents() {
		Map<ItemVariant, Long> contents = new HashMap<>();
		for (Store store : stores) {
			for (StorageView<ItemVariant> view : store.storage.nonEmptyViews()) {
				contents.merge(view.getResource(), view.getAmount(), Long::sum);
			}
		}
		return contents;
	}

	/** Takes up to {@code amount} and returns how many it was. */
	int take(ItemVariant variant, int amount) {
		long taken = 0;
		try (Transaction transaction = Transaction.openOuter()) {
			for (Store store : stores) {
				if (taken < amount && !store.entity.isRemoved()) {
					taken += store.storage.extract(variant, amount - taken, transaction);
				}
			}
			transaction.commit();
		}
		return (int) taken;
	}

	/** Puts items to others of their kind if possible and returns how many found a place. */
	int put(ItemVariant variant, int amount) {
		long left = amount;
		try (Transaction transaction = Transaction.openOuter()) {
			Set<Store> tried = new HashSet<>();
			for (Predicate<Store> first : List.<Predicate<Store>>of(store -> store.has(variant), store -> !store.undecided(), store -> true)) {
				for (Store store : stores) {
					if (left > 0 && !store.entity.isRemoved() && !tried.contains(store) && first.test(store)) {
						tried.add(store);
						left -= store.storage.insert(variant, left, transaction);
					}
				}
			}
			transaction.commit();
		}
		return amount - (int) left;
	}
}

package dev.hemicraft.logistics.pipe;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import org.jspecify.annotations.Nullable;

/**
 * Finds out how many more items the inventories behind a pipe have room for (ADR-0052). Pipes only let in what fits, counting what is
 * already on its way, so a full factory stops instead of spilling. Used on the server thread only.
 */
final class PipeRoom {
	/** Changes whenever a pipe appears or disappears; pipes remember their neighbours until then. */
	static int topology;
	private static int search;

	private record End(PipeBlockEntity pipe, Direction side) {
	}

	private PipeRoom() {
	}

	/** Room for {@code variant} behind {@code start}, at most {@code wanted}. The block on side {@code from} does not count. */
	static long find(ServerLevel level, PipeBlockEntity start, @Nullable Direction from, ItemVariant variant, long wanted, @Nullable TransactionContext outer) {
		int id = ++search;
		List<PipeBlockEntity> pipes = new ArrayList<>();
		List<End> ends = new ArrayList<>();
		long travelling = 0;
		start.visited = id;
		pipes.add(start);
		for (int i = 0; i < pipes.size(); i++) {
			PipeBlockEntity pipe = pipes.get(i);
			if (pipe.type() == PipeType.VOID) {
				return wanted;
			}
			for (TravellingItem item : pipe.items()) {
				if (variant.matches(item.stack)) {
					travelling += item.stack.getCount();
				}
			}
			for (Direction side : Direction.values()) {
				if (!pipe.leadsTo(side, variant)) {
					continue;
				}
				PipeBlockEntity next = pipe.neighbor(level, side);
				if (next == null) {
					if (!pipe.type().extracts() && (pipe != start || side != from)) {
						ends.add(new End(pipe, side));
					}
				} else if (next.visited != id && !AbstractPipeBlock.closed(level, next.getBlockPos(), next.getBlockState())) {
					next.visited = id;
					pipes.add(next);
				}
			}
		}
		long room = 0;
		for (End end : ends) {
			Storage<ItemVariant> storage = ItemStorage.SIDED.find(level, end.pipe.getBlockPos().relative(end.side), end.side.getOpposite());
			if (storage != null) {
				try (Transaction simulation = Transaction.openNested(outer)) {
					room += storage.insert(variant, wanted + travelling - room, simulation);
				}
				if (room >= wanted + travelling) {
					break;
				}
			}
		}
		return Math.max(0, room - travelling);
	}
}

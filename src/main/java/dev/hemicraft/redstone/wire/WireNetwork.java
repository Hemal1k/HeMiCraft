package dev.hemicraft.redstone.wire;

import dev.hemicraft.redstone.part.Part;
import dev.hemicraft.redstone.part.PartHostBlockEntity;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * Finds the net of connected wires around a changed wire, reads its external inputs, solves it with {@link WireNet}
 * and writes the result back. Like Project Red (and vanilla dust), wires are muted while inputs are read, so wires never
 * power each other through blocks, only through links.
 *
 * <p>Links of a wire on face F towards side D, first match wins: an <b>inside corner</b> (a wire on face D in the same
 * space), <b>straight</b> (a wire on face F in the next space), an <b>outside corner</b> (around the edge of the block
 * the wire lies on, when the space in between is free).
 */
public final class WireNetwork {
	/** Safety cap for one net. */
	public static final int MAX_WIRES = 16_384;

	private static boolean muted;
	private static boolean notifying;

	private WireNetwork() {
	}

	/** True while a net reads its inputs: wires then emit no vanilla power. */
	public static boolean muted() {
		return muted;
	}

	/** True while a solved net updates its neighbours: wires then ignore those updates (they are already current). */
	public static boolean notifying() {
		return notifying;
	}

	public record Link(PartHostBlockEntity host, int slot, WirePart wire, Direction side, boolean external) {
	}

	private record Ref(PartHostBlockEntity host, int slot, WirePart wire) {
		long key() {
			return host.getBlockPos().asLong() * 8 + slot;
		}
	}

	/** Wires the wire in {@code slot} of {@code host} links to. */
	public static List<Link> links(Level level, PartHostBlockEntity host, int slot, WirePart wire) {
		List<Link> links = new ArrayList<>(4);
		Direction face = Direction.values()[slot];
		BlockPos pos = host.getBlockPos();
		for (Direction side : Direction.values()) {
			if (side.getAxis() == face.getAxis()) {
				continue;
			}
			if (host.part(side.ordinal()) instanceof WirePart inside) {
				if (wire.connectsTo(inside)) {
					links.add(new Link(host, side.ordinal(), inside, side, false));
				}
				continue;
			}
			BlockPos next = pos.relative(side);
			if (!level.isLoaded(next) || !level.isLoaded(next.relative(face))) {
				continue; // a wire ends where the loaded world ends; loading more would only move the end
			}
			PartHostBlockEntity nextHost = level.getBlockEntity(next) instanceof PartHostBlockEntity h ? h : null;
			if (nextHost != null && nextHost.part(slot) != null) {
				if (nextHost.part(slot) instanceof WirePart straight && wire.connectsTo(straight)) {
					links.add(new Link(nextHost, slot, straight, side, false));
				}
				continue;
			}
			if (nextHost == null && !level.getBlockState(next).canBeReplaced()) {
				continue;
			}
			int cornerSlot = side.getOpposite().ordinal();
			if (level.getBlockEntity(next.relative(face)) instanceof PartHostBlockEntity cornerHost
					&& cornerHost.part(cornerSlot) instanceof WirePart corner && wire.connectsTo(corner)) {
				links.add(new Link(cornerHost, cornerSlot, corner, side, true));
			}
		}
		return links;
	}

	/** Sides where a non-wire part (a gate) on the same face in the next space takes a wire arm; see {@link Part#attachesWire}. */
	static int attachments(Level level, PartHostBlockEntity host, int slot, WirePart wire) {
		Direction face = Direction.values()[slot];
		int mask = 0;
		for (Direction side : Direction.values()) {
			if (side.getAxis() == face.getAxis() || host.part(side.ordinal()) != null) {
				continue;
			}
			if (level.isLoaded(host.getBlockPos().relative(side)) && level.getBlockEntity(host.getBlockPos().relative(side)) instanceof PartHostBlockEntity next
					&& next.part(slot) instanceof Part part && !(part instanceof WirePart)
					&& part.attachesWire(slot, side.getOpposite(), wire.kind() == WireKind.BUNDLED)) {
				mask |= 1 << side.ordinal();
			}
		}
		return mask;
	}

	/** Solves the net that contains the wire in {@code slot} of {@code start}. */
	public static void solve(ServerLevel level, PartHostBlockEntity start, int slot) {
		if (muted || !(start.part(slot) instanceof WirePart first)) {
			return;
		}
		List<Ref> wires = new ArrayList<>();
		List<List<Link>> wireLinks = new ArrayList<>();
		Long2IntOpenHashMap index = new Long2IntOpenHashMap();
		index.defaultReturnValue(-1);
		ArrayDeque<Ref> queue = new ArrayDeque<>();
		Ref origin = new Ref(start, slot, first);
		index.put(origin.key(), 0);
		wires.add(origin);
		queue.add(origin);
		while (!queue.isEmpty() && wires.size() < MAX_WIRES) {
			Ref ref = queue.poll();
			List<Link> links = links(level, ref.host(), ref.slot(), ref.wire());
			wireLinks.add(links);
			for (Link link : links) {
				Ref next = new Ref(link.host(), link.slot(), link.wire());
				if (index.get(next.key()) < 0) {
					index.put(next.key(), wires.size());
					wires.add(next);
					queue.add(next);
				}
			}
		}
		while (wireLinks.size() < wires.size()) {
			wireLinks.add(List.of());
		}

		int[] base = new int[wires.size()];
		int nodes = 0;
		for (int i = 0; i < wires.size(); i++) {
			base[i] = nodes;
			nodes += wires.get(i).wire().nodes();
		}
		IntArrayList[] adjacency = new IntArrayList[nodes];
		for (int n = 0; n < nodes; n++) {
			adjacency[n] = new IntArrayList(4);
		}
		for (int i = 0; i < wires.size(); i++) {
			WirePart wire = wires.get(i).wire();
			for (Link link : wireLinks.get(i)) {
				int j = index.get(new Ref(link.host(), link.slot(), link.wire()).key());
				if (j < 0) {
					continue;
				}
				addEdges(adjacency, wire, base[i], link.wire(), base[j]);
			}
		}

		int[] input = new int[nodes];
		muted = true;
		try {
			for (int i = 0; i < wires.size(); i++) {
				Ref ref = wires.get(i);
				ref.wire().readInputs(level, ref.host().getBlockPos(), Direction.values()[ref.slot()], sides(wireLinks.get(i)), input, base[i]);
			}
		} finally {
			muted = false;
		}

		int[][] graph = new int[nodes][];
		for (int n = 0; n < nodes; n++) {
			graph[n] = adjacency[n].toIntArray();
		}
		int[] strength = WireNet.solve(graph, input);

		Set<PartHostBlockEntity> changedHosts = new LinkedHashSet<>();
		List<Ref> changedWires = new ArrayList<>();
		for (int i = 0; i < wires.size(); i++) {
			Ref ref = wires.get(i);
			int links = sides(wireLinks.get(i));
			int external = 0;
			for (Link link : wireLinks.get(i)) {
				if (link.external()) {
					external |= 1 << link.side().ordinal();
				}
			}
			int attached = attachments(level, ref.host(), ref.slot(), ref.wire());
			if (ref.wire().apply(strength, base[i], links, external, attached)) {
				changedHosts.add(ref.host());
				changedWires.add(ref);
			}
		}
		notifying = true;
		try {
			for (PartHostBlockEntity host : changedHosts) {
				host.partsUpdated();
			}
			for (Ref ref : changedWires) {
				BlockPos pos = ref.host().getBlockPos();
				level.updateNeighborsAt(pos, ref.host().getBlockState().getBlock());
				if (ref.wire().kind() == WireKind.RED_ALLOY) {
					level.updateNeighborsAt(pos.relative(Direction.values()[ref.slot()]), ref.host().getBlockState().getBlock());
				}
			}
		} finally {
			notifying = false;
		}
	}

	private static int sides(List<Link> links) {
		int mask = 0;
		for (Link link : links) {
			mask |= 1 << link.side().ordinal();
		}
		return mask;
	}

	private static void addEdges(IntArrayList[] adjacency, WirePart from, int fromBase, WirePart to, int toBase) {
		boolean fromBundled = from.kind() == WireKind.BUNDLED;
		boolean toBundled = to.kind() == WireKind.BUNDLED;
		if (fromBundled && toBundled) {
			for (int c = 0; c < WirePart.CHANNELS; c++) {
				adjacency[fromBase + c].add(toBase + c);
			}
		} else if (fromBundled) {
			adjacency[fromBase + to.color().getId()].add(toBase);
		} else if (toBundled) {
			adjacency[fromBase].add(toBase + from.color().getId());
		} else {
			adjacency[fromBase].add(toBase);
		}
	}
}

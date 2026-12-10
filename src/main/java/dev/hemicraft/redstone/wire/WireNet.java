package dev.hemicraft.redstone.wire;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure signal solver for a wire graph (design/multipart.md §3.1). Every node is one signal carrier: a red alloy or
 * insulated wire, or one channel of a bundled cable. Strengths run from 0 to {@link #MAX}; a signal loses
 * {@link #DECAY} per wire segment, so a fully powered wire reaches {@code MAX} segments. The result depends only on the
 * inputs, so loops of wires never keep themselves powered.
 */
public final class WireNet {
	public static final int MAX = 255;
	public static final int DECAY = 1;

	private WireNet() {
	}

	/**
	 * @param adjacency neighbours of every node (edges must be listed from both ends)
	 * @param input external input strength of every node, 0..{@link #MAX}
	 * @return the strength of every node
	 */
	public static int[] solve(int[][] adjacency, int[] input) {
		int n = input.length;
		int[] strength = new int[n];
		// bucket queue by strength, highest first: every node settles at the first (highest) strength it is reached with
		List<List<Integer>> buckets = new ArrayList<>(MAX + 1);
		for (int s = 0; s <= MAX; s++) {
			buckets.add(new ArrayList<>());
		}
		for (int node = 0; node < n; node++) {
			int s = Math.clamp(input[node], 0, MAX);
			if (s > 0) {
				strength[node] = s;
				buckets.get(s).add(node);
			}
		}
		for (int s = MAX; s > 0; s--) {
			List<Integer> bucket = buckets.get(s);
			for (int i = 0; i < bucket.size(); i++) {
				int node = bucket.get(i);
				if (strength[node] != s) {
					continue;
				}
				int next = s - DECAY;
				if (next <= 0) {
					continue;
				}
				for (int neighbour : adjacency[node]) {
					if (strength[neighbour] < next) {
						strength[neighbour] = next;
						buckets.get(next).add(neighbour);
					}
				}
			}
		}
		return strength;
	}

	/** Vanilla redstone level (0..15) → wire strength. Wires are digital like in Project Red: any signal is full. */
	public static int fromVanilla(int level) {
		return level > 0 ? MAX : 0;
	}

	/** Wire strength → vanilla redstone level: any signal is a full 15. */
	public static int toVanilla(int strength) {
		return strength > 0 ? 15 : 0;
	}
}

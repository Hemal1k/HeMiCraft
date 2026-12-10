package dev.hemicraft.energy.net;

import java.util.function.Predicate;
import dev.hemicraft.api.energy.EnergySink;
import dev.hemicraft.api.energy.EnergySource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

/**
 * Pure energy distribution over an abstract cable graph (no Minecraft types; JUnit-tested).
 * <p>
 * Built once per topology change. For every source, a Dijkstra by loss over the cables gives each sink its path
 * loss, the smallest cable capacity on that path, and the cable with that capacity. Each tick, every source sends
 * its offer to the sinks in order of path loss (nearest first, as in IC2). Losses are counted per packet in
 * milli-EU, with a remainder kept per route so small losses are not rounded away. See docs/design/energy.md §4.
 */
public final class EnergyNetSolver {
	/** Cable index used for a source and a sink that touch each other directly, without cables. */
	public static final int DIRECT = -1;

	private final int cableCount;
	private final Route[][] routes;
	private final EnergySource[] sources;
	private final Predicate<Object> relay;

	private EnergyNetSolver(int cableCount, EnergySource[] sources, Route[][] routes, Predicate<Object> relay) {
		this.relay = relay;
		this.cableCount = cableCount;
		this.sources = sources;
		this.routes = routes;
	}

	public int cableCount() {
		return cableCount;
	}

	public int sourceCount() {
		return sources.length;
	}

	/** Routes of one source, nearest first (for tests and debugging). */
	public List<Route> routesOf(int source) {
		return List.of(routes[source]);
	}

	/**
	 * Distributes energy for one tick. World changes (explosions, burnt cables) are only reported, never applied here.
	 *
	 * @param checkOvervoltage false when overvoltage is configured to be ignored
	 * @param cableBurn        whether cables carrying a packet larger than their capacity burn
	 */
	public TickResult tick(boolean checkOvervoltage, boolean cableBurn) {
		return tick(checkOvervoltage, false, cableBurn);
	}

	/** @param refuse whether sinks take nothing from a source above their tier, instead of taking it and suffering for it */
	public TickResult tick(boolean checkOvervoltage, boolean refuse, boolean cableBurn) {
		TickResult result = new TickResult();
		for (int s = 0; s < sources.length; s++) {
			EnergySource source = sources[s];
			long offer = source.offer();
			if (offer <= 0) {
				continue;
			}
			long packet = Math.min(offer, source.sourceTier().packet());
			long remaining = offer;
			for (Route route : routes[s]) {
				if (remaining <= 0) {
					break;
				}
				EnergySink sink = route.sink;
				if (sink.owner() == source.owner()) {
					continue;
				}
				long demand = sink.demand();
				if (demand <= 0 || packet * 1000 <= route.lossMilli) {
					continue;
				}
				if (cableBurn && packet > route.capacity) {
					result.burntCables.add(route.weakestCable);
					drawn(result, source, offer - remaining);
					return result; // the topology changes; the net is rebuilt before the next tick
				}
				if (refuse && sink.tierChecked() && packet > sink.sinkTier().tolerance()) {
					result.overvoltages.add(new Overvoltage(sink, packet));
					continue;
				}
				long send = Math.min(remaining, demand + lossFor(demand, packet, route.lossMilli));
				long lossMilli = ceilDiv(send, packet) * route.lossMilli + route.carryMilli;
				long lossEu = lossMilli / 1000;
				long delivered = Math.min(Math.max(0, send - lossEu), demand);
				if (delivered <= 0) {
					continue;
				}
				route.carryMilli = lossMilli % 1000;
				long accepted = sink.accept(delivered);
				if (accepted > 0) {
					for (int cable : route.watched) {
						result.carried.add(cable);
					}
				}
				long drawn = Math.min(remaining, accepted + lossEu);
				remaining -= drawn;
				result.delivered += accepted;
				if (!relay.test(sink.owner())) {
					result.consumed += accepted;
				}
				result.lost += drawn - accepted;
				long arrivedPacket = Math.min(packet, send);
				if (checkOvervoltage && sink.tierChecked() && arrivedPacket > sink.sinkTier().tolerance()) {
					result.overvoltages.add(new Overvoltage(sink, arrivedPacket));
				}
			}
			drawn(result, source, offer - remaining);
		}
		return result;
	}

	private void drawn(TickResult result, EnergySource source, long amount) {
		if (amount > 0) {
			source.draw(amount);
			if (!relay.test(source.owner())) {
				result.produced += amount;
			}
		}
	}

	private static long lossFor(long amount, long packet, long lossMilliPerPacket) {
		return ceilDiv(ceilDiv(amount, packet) * lossMilliPerPacket, 1000);
	}

	private static long ceilDiv(long a, long b) {
		return -Math.floorDiv(-a, b);
	}

	/** A precomputed path from one source to one sink. */
	public static final class Route {
		final EnergySink sink;
		final long lossMilli;
		final long capacity;
		final int weakestCable;
		/** Watched cables (detector cables) on the way. */
		int[] watched = new int[0];
		long carryMilli;

		Route(EnergySink sink, long lossMilli, long capacity, int weakestCable) {
			this.sink = sink;
			this.lossMilli = lossMilli;
			this.capacity = capacity;
			this.weakestCable = weakestCable;
		}

		public EnergySink sink() {
			return sink;
		}

		public long lossMilli() {
			return lossMilli;
		}

		public long capacity() {
			return capacity;
		}

		public int weakestCable() {
			return weakestCable;
		}
	}

	public record Overvoltage(EnergySink sink, long packet) {
	}

	/** What happened during a tick; the caller applies the world changes. */
	public static final class TickResult {
		public final List<Overvoltage> overvoltages = new ArrayList<>(0);
		public final List<Integer> burntCables = new ArrayList<>(0);
		/** Watched cables that carried energy. */
		public final java.util.Set<Integer> carried = new java.util.HashSet<>(0);
		public long delivered;
		public long lost;
		/** Taken from sources that are not relays. */
		public long produced;
		/** Delivered to sinks that are not relays. */
		public long consumed;
	}

	/** Collects cables, connections and endpoint attachments, then precomputes all routes. */
	public static final class Builder {
		private final List<long[]> cables = new ArrayList<>();
		private final java.util.Set<Integer> watched = new java.util.HashSet<>();
		private final List<int[]> edges = new ArrayList<>();
		private final List<EnergySource> sources = new ArrayList<>();
		private final List<Integer> sourceCables = new ArrayList<>();
		private final List<EnergySink> sinks = new ArrayList<>();
		private final List<Integer> sinkCables = new ArrayList<>();
		private final List<EnergySource> directSources = new ArrayList<>();
		private final List<EnergySink> directSinks = new ArrayList<>();

		/** Adds a cable block; returns its index. */
		public int cable(long lossMilli, long capacity) {
			cables.add(new long[] {lossMilli, capacity});
			return cables.size() - 1;
		}

		/** Reports when energy passes this cable ({@link TickResult#carried}). */
		public Builder watch(int cable) {
			watched.add(cable);
			return this;
		}

		public Builder connect(int cableA, int cableB) {
			edges.add(new int[] {cableA, cableB});
			return this;
		}

		public Builder source(int cable, EnergySource source) {
			sources.add(source);
			sourceCables.add(cable);
			return this;
		}

		public Builder sink(int cable, EnergySink sink) {
			sinks.add(sink);
			sinkCables.add(cable);
			return this;
		}

		/** A source face touching a sink face directly. */
		public Builder direct(EnergySource source, EnergySink sink) {
			directSources.add(source);
			directSinks.add(sink);
			return this;
		}

		public boolean isEmpty() {
			return sources.isEmpty() && directSources.isEmpty();
		}

		public EnergyNetSolver build() {
			return build(owner -> false);
		}

		/** @param relay owners that only store or convert energy */
		public EnergyNetSolver build(Predicate<Object> relay) {
			int n = cables.size();
			long[] loss = new long[n];
			long[] capacity = new long[n];
			for (int i = 0; i < n; i++) {
				loss[i] = cables.get(i)[0];
				capacity[i] = cables.get(i)[1];
			}
			List<List<Integer>> adjacency = new ArrayList<>(n);
			for (int i = 0; i < n; i++) {
				adjacency.add(new ArrayList<>(2));
			}
			for (int[] edge : edges) {
				adjacency.get(edge[0]).add(edge[1]);
				adjacency.get(edge[1]).add(edge[0]);
			}

			// Group by object, so a source attached at several cables gets one route list.
			List<EnergySource> uniqueSources = new ArrayList<>();
			List<List<Integer>> sourceAttachments = new ArrayList<>();
			for (int i = 0; i < sources.size(); i++) {
				int index = indexOfIdentity(uniqueSources, sources.get(i));
				if (index < 0) {
					uniqueSources.add(sources.get(i));
					sourceAttachments.add(new ArrayList<>());
					index = uniqueSources.size() - 1;
				}
				sourceAttachments.get(index).add(sourceCables.get(i));
			}
			for (EnergySource direct : directSources) {
				if (indexOfIdentity(uniqueSources, direct) < 0) {
					uniqueSources.add(direct);
					sourceAttachments.add(new ArrayList<>());
				}
			}

			Route[][] routes = new Route[uniqueSources.size()][];
			long[] dist = new long[n];
			int[] prev = new int[n];
			for (int s = 0; s < uniqueSources.size(); s++) {
				dijkstra(loss, adjacency, sourceAttachments.get(s), dist, prev);
				List<Route> list = new ArrayList<>();
				for (int k = 0; k < sinks.size(); k++) {
					int target = sinkCables.get(k);
					if (dist[target] == Long.MAX_VALUE) {
						continue;
					}
					long minCapacity = Long.MAX_VALUE;
					int weakest = target;
					List<Integer> seen = new ArrayList<>(0);
					for (int c = target; c >= 0; c = prev[c]) {
						if (capacity[c] < minCapacity) {
							minCapacity = capacity[c];
							weakest = c;
						}
						if (watched.contains(c)) {
							seen.add(c);
						}
					}
					Route route = new Route(sinks.get(k), dist[target], minCapacity, weakest);
					route.watched = seen.stream().mapToInt(Integer::intValue).toArray();
					addRoute(list, route);
				}
				for (int d = 0; d < directSources.size(); d++) {
					if (directSources.get(d) == uniqueSources.get(s)) {
						addRoute(list, new Route(directSinks.get(d), 0, Long.MAX_VALUE, DIRECT));
					}
				}
				list.sort(Comparator.comparingLong(Route::lossMilli));
				routes[s] = list.toArray(new Route[0]);
			}
			return new EnergyNetSolver(n, uniqueSources.toArray(new EnergySource[0]), routes, relay);
		}

		/** A sink reachable through several attachments keeps only its cheapest route. */
		private static void addRoute(List<Route> list, Route route) {
			for (int i = 0; i < list.size(); i++) {
				if (list.get(i).sink == route.sink) {
					if (route.lossMilli < list.get(i).lossMilli) {
						list.set(i, route);
					}
					return;
				}
			}
			list.add(route);
		}

		private static <T> int indexOfIdentity(List<T> list, T value) {
			for (int i = 0; i < list.size(); i++) {
				if (list.get(i) == value) {
					return i;
				}
			}
			return -1;
		}

		/** Multi-start Dijkstra. The cost of a path includes the loss of every cable on it, start and end included. */
		private static void dijkstra(long[] loss, List<List<Integer>> adjacency, List<Integer> starts, long[] dist, int[] prev) {
			Arrays.fill(dist, Long.MAX_VALUE);
			Arrays.fill(prev, -1);
			PriorityQueue<long[]> queue = new PriorityQueue<>(Comparator.comparingLong(e -> e[0]));
			for (int start : starts) {
				if (loss[start] < dist[start]) {
					dist[start] = loss[start];
					queue.add(new long[] {dist[start], start});
				}
			}
			while (!queue.isEmpty()) {
				long[] entry = queue.poll();
				int node = (int) entry[1];
				if (entry[0] > dist[node]) {
					continue;
				}
				for (int next : adjacency.get(node)) {
					long candidate = dist[node] + loss[next];
					if (candidate < dist[next]) {
						dist[next] = candidate;
						prev[next] = node;
						queue.add(new long[] {candidate, next});
					}
				}
			}
		}
	}
}

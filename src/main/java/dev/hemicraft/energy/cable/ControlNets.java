package dev.hemicraft.energy.cable;

import dev.hemicraft.energy.storage.StorageBlockEntity;
import dev.hemicraft.api.redstone.BundledApi;
import dev.hemicraft.redstone.part.PartHostBlockEntity;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.jspecify.annotations.Nullable;

/**
 * Control cores of one level (ADR-0066): insulated cables with a red alloy core carry 16 bundled channels next to
 * their energy. A plain redstone signal into a core sets channel white; bundled cables and gates on a block beside
 * it set their channels, and storage blocks light one channel per sixteenth they are full. Machines beside a core read it like a bundled cable. The bridge is one way: cores do not
 * feed bundled cables back, so no signal can hold itself up in a loop.
 */
public final class ControlNets {
	private static final Map<ServerLevel, ControlNets> BY_LEVEL = new IdentityHashMap<>();
	/** Cores are read every other tick, like a redstone repeater's delay. */
	private static final int INTERVAL = 2;

	private final ServerLevel level;
	private final Set<BlockPos> cores = new HashSet<>();
	private final List<Net> nets = new ArrayList<>();
	private final Map<BlockPos, Net> byCable = new HashMap<>();
	private long version;
	private long builtVersion = -1;

	/** One connected run of cores, the faces it touches and the strength of each channel. */
	private static final class Net {
		final Set<BlockPos> cables = new LinkedHashSet<>();
		/** Blocks beside the cables, with the direction from the cable to them. */
		final List<Map.Entry<BlockPos, Direction>> sides = new ArrayList<>();
		int[] values = new int[BundledApi.CHANNELS];
		long readAt = -1;
	}

	private ControlNets(ServerLevel level) {
		this.level = level;
	}

	public static void init() {
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			ControlNets nets = BY_LEVEL.get(level);
			if (nets != null && level.getGameTime() % INTERVAL == 0) {
				nets.tick();
			}
		});
		ServerChunkEvents.CHUNK_LOAD.register((level, chunk, created) -> get(level).scan(chunk));
		ServerChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> {
			ControlNets nets = BY_LEVEL.get(level);
			if (nets != null && nets.cores.removeIf(pos -> ChunkPos.containing(pos).equals(chunk.getPos()))) {
				nets.version++;
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> BY_LEVEL.clear());
	}

	public static ControlNets get(ServerLevel level) {
		return BY_LEVEL.computeIfAbsent(level, ControlNets::new);
	}

	/** A core was added or removed, or a cable beside one changed. */
	public static void changed(Level level, BlockPos pos, boolean core) {
		if (level instanceof ServerLevel server) {
			ControlNets nets = get(server);
			if (core) {
				nets.cores.add(pos.immutable());
			} else {
				nets.cores.remove(pos);
			}
			nets.version++;
		}
	}

	private void scan(LevelChunk chunk) {
		LevelChunkSection[] sections = chunk.getSections();
		for (int i = 0; i < sections.length; i++) {
			LevelChunkSection section = sections[i];
			if (!section.maybeHas(ControlNets::isCore)) {
				continue;
			}
			int bottom = chunk.getSectionYFromSectionIndex(i) << 4;
			for (int y = 0; y < 16; y++) {
				for (int z = 0; z < 16; z++) {
					for (int x = 0; x < 16; x++) {
						if (isCore(section.getBlockState(x, y, z))) {
							cores.add(new BlockPos(chunk.getPos().getMinBlockX() + x, bottom + y, chunk.getPos().getMinBlockZ() + z));
							version++;
						}
					}
				}
			}
		}
	}

	public static boolean isCore(BlockState state) {
		return state.getBlock() instanceof CableBlock && state.getValue(CableBlock.CORE);
	}

	/** Strength 0..255 of {@code channel} in the core at {@code pos}. */
	public int signal(BlockPos pos, int channel) {
		Net net = net(pos);
		if (net == null) {
			return 0;
		}
		if (net.readAt < 0) {
			net.values = read(net);
			net.readAt = level.getGameTime();
		}
		return net.values[channel];
	}

	/** Bit mask of the channels above 0 in the core at {@code pos}. */
	public int channels(BlockPos pos) {
		int mask = 0;
		for (int c = 0; c < BundledApi.CHANNELS; c++) {
			if (signal(pos, c) > 0) {
				mask |= 1 << c;
			}
		}
		return mask;
	}

	private @Nullable Net net(BlockPos pos) {
		if (builtVersion != version) {
			rebuild();
		}
		return byCable.get(pos);
	}

	private void tick() {
		if (builtVersion != version) {
			rebuild();
		}
		for (Net net : List.copyOf(nets)) {
			int[] now = read(net);
			boolean first = net.readAt < 0;
			net.readAt = level.getGameTime();
			if (!Arrays.equals(now, net.values)) {
				net.values = now;
				if (!first || Arrays.stream(now).anyMatch(v -> v > 0)) {
					notify(net);
				}
			}
		}
	}

	private void rebuild() {
		builtVersion = version;
		Map<BlockPos, int[]> old = new HashMap<>();
		for (Net net : nets) {
			for (BlockPos cable : net.cables) {
				old.put(cable, net.values);
			}
		}
		nets.clear();
		byCable.clear();
		cores.removeIf(pos -> level.isLoaded(pos) && !isCore(level.getBlockState(pos)));
		for (BlockPos start : cores) {
			if (byCable.containsKey(start) || !level.isLoaded(start)) {
				continue;
			}
			Net net = new Net();
			ArrayDeque<BlockPos> queue = new ArrayDeque<>();
			queue.add(start);
			net.cables.add(start);
			while (!queue.isEmpty()) {
				BlockPos pos = queue.poll();
				for (Direction direction : Direction.values()) {
					BlockPos next = pos.relative(direction);
					if (!level.isLoaded(next)) {
						continue;
					}
					BlockState state = level.getBlockState(next);
					if (isCore(state)) {
						if (net.cables.add(next)) {
							queue.add(next);
						}
					} else if (!(state.getBlock() instanceof CableBlock)) {
						net.sides.add(Map.entry(next, direction));
					}
				}
			}
			int[] before = old.get(start);
			if (before != null) {
				net.values = before;
				net.readAt = level.getGameTime();
			}
			nets.add(net);
			net.cables.forEach(cable -> byCable.put(cable, net));
		}
	}

	/** What the blocks beside the net put on it now. */
	private int[] read(Net net) {
		int[] values = new int[BundledApi.CHANNELS];
		for (Map.Entry<BlockPos, Direction> side : net.sides) {
			BlockPos pos = side.getKey();
			Direction towardsCable = side.getValue().getOpposite();
			int redstone = level.getSignal(pos, side.getValue());
			values[0] = Math.max(values[0], redstone * 17);
			if (level.getBlockEntity(pos) instanceof PartHostBlockEntity) {
				BundledApi.BundledReader parts = BundledApi.READER.find(level, pos, towardsCable);
				if (parts != null) {
					for (int c = 0; c < BundledApi.CHANNELS; c++) {
						values[c] = Math.max(values[c], parts.bundledSignal(c));
					}
				}
			} else if (level.getBlockEntity(pos) instanceof StorageBlockEntity) {
				// storage blocks light one channel per sixteenth they are full
				BundledApi.BundledEmitter storage = BundledApi.EMITTER.find(level, pos, towardsCable);
				if (storage != null) {
					for (int c = 0; c < BundledApi.CHANNELS; c++) {
						values[c] = Math.max(values[c], storage.bundledSignal(c));
					}
				}
			}
		}
		return values;
	}

	/** Lets the blocks beside the net react, as a redstone wire would. */
	private void notify(Net net) {
		Set<BlockPos> done = new HashSet<>();
		for (Map.Entry<BlockPos, Direction> side : net.sides) {
			if (done.add(side.getKey())) {
				BlockPos cable = side.getKey().relative(side.getValue().getOpposite());
				level.neighborChanged(side.getKey(), level.getBlockState(cable).getBlock(), null);
			}
		}
	}
}

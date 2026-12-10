package dev.hemicraft.energy.net;

import dev.hemicraft.energy.cable.SwitchedCableBlock;
import org.jspecify.annotations.Nullable;
import dev.hemicraft.energy.transformer.TransformerBlockEntity;
import dev.hemicraft.energy.storage.StorageBlockEntity;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.LevelChunk;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import dev.hemicraft.api.energy.EnergyPort;
import dev.hemicraft.HeMiCraft;
import dev.hemicraft.api.energy.EnergyApi;
import dev.hemicraft.api.energy.EnergySink;
import dev.hemicraft.api.energy.EnergySource;
import dev.hemicraft.core.config.CommonConfig;
import dev.hemicraft.energy.cable.CableBlock;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerBlockEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import team.reborn.energy.api.EnergyStorage;

/**
 * Energy nets of one level. Nets are transient: any topology change (cable placed or broken, endpoint loaded or
 * unloaded) bumps a version, and all nets are rebuilt lazily from the world before the next distribution. Building
 * starts from the known sources, so a level without generators costs nothing.
 */
public final class EnergyNets {
	private static final Map<ServerLevel, EnergyNets> BY_LEVEL = new IdentityHashMap<>();

	private final ServerLevel level;
	private final Set<BlockPos> sources = new HashSet<>();
	private final List<Net> nets = new ArrayList<>();
	/** Detector cables that carried energy in the last tick. */
	private Set<BlockPos> detecting = new HashSet<>();
	/** Every cable and connected block with its grid; made when somebody asks. */
	private @Nullable Map<BlockPos, EnergyGrid> grids;
	private long version;
	private long builtVersion = -1;

	private EnergyNets(ServerLevel level) {
		this.level = level;
	}

	public static void init() {
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			EnergyNets nets = BY_LEVEL.get(level);
			if (nets != null) {
				nets.tick();
			}
		});
		ServerBlockEntityEvents.BLOCK_ENTITY_LOAD.register((blockEntity, level) -> get(level).onEndpointChange(blockEntity, true));
		ServerBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register((blockEntity, level) -> {
			EnergyNets nets = BY_LEVEL.get(level);
			if (nets != null) {
				nets.onEndpointChange(blockEntity, false);
			}
		});
		// cables have no block entity: a chunk that holds only cables must still connect its neighbours
		ServerChunkEvents.CHUNK_LOAD.register((level, chunk, created) -> onChunkChange(level, chunk));
		ServerChunkEvents.CHUNK_UNLOAD.register(EnergyNets::onChunkChange);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> BY_LEVEL.clear());
	}

	public static EnergyNets get(ServerLevel level) {
		return BY_LEVEL.computeIfAbsent(level, EnergyNets::new);
	}

	/** Marks every net of the level for rebuild (cable placed, broken or reconnected). */
	public static void markDirty(Level level) {
		if (level instanceof ServerLevel server) {
			get(server).version++;
		}
	}

	private static void onChunkChange(ServerLevel level, LevelChunk chunk) {
		EnergyNets nets = BY_LEVEL.get(level);
		if (nets == null || nets.sources.isEmpty()) {
			return;
		}
		for (LevelChunkSection section : chunk.getSections()) {
			if (section.maybeHas(state -> state.getBlock() instanceof CableBlock)) {
				nets.version++;
				return;
			}
		}
	}

	/** Number of nets after the last rebuild (for tests and debugging). */
	public int netCount() {
		return nets.size();
	}

	/** The grid of the cable or connected block at {@code pos}. */
	public @Nullable EnergyGrid grid(BlockPos pos) {
		if (grids == null) {
			grids = new HashMap<>();
			for (Net net : nets) {
				EnergyGrid grid = new EnergyGrid();
				grid.nets.add(net);
				for (BlockPos endpoint : net.endpoints) {
					if (isRelay(level.getBlockEntity(endpoint))) {
						grid.relays.add(endpoint);
						EnergyGrid behind = grids.get(endpoint);
						if (behind != null && behind != grid) {
							grid.nets.addAll(behind.nets);
							grid.relays.addAll(behind.relays);
							grids.replaceAll((at, old) -> old == behind ? grid : old);
						}
					}
				}
				net.cables.forEach(cable -> grids.put(cable, grid));
				net.endpoints.forEach(endpoint -> grids.put(endpoint, grid));
			}
		}
		return grids.get(pos);
	}

	private static boolean isRelay(@Nullable Object owner) {
		return owner instanceof StorageBlockEntity || owner instanceof TransformerBlockEntity;
	}

	private void onEndpointChange(BlockEntity blockEntity, boolean loaded) {
		BlockPos pos = blockEntity.getBlockPos().immutable();
		BlockState state = blockEntity.getBlockState();
		boolean source = false;
		boolean endpoint = false;
		for (Direction direction : Direction.values()) {
			if (EnergyApi.SOURCE.find(level, pos, state, blockEntity, direction) != null) {
				source = true;
				endpoint = true;
				break;
			}
			if (EnergyApi.SINK.find(level, pos, state, blockEntity, direction) != null) {
				endpoint = true;
				continue;
			}
			EnergyStorage storage = EnergyStorage.SIDED.find(level, pos, state, blockEntity, direction);
			if (storage != null) {
				endpoint = true;
				if (isForeignSource(state, storage)) {
					source = true;
					break;
				}
			}
		}
		// never removed here: another source may already stand at this position (frames, replaced blocks); rebuild() drops
		// the ones that are gone
		if (source && loaded) {
			sources.add(pos);
		}
		if (endpoint) {
			version++;
		}
	}

	private void tick() {
		if (builtVersion != version) {
			rebuild();
		}
		if (nets.isEmpty()) {
			return;
		}
		CommonConfig.Energy config = CommonConfig.get().energy;
		boolean checkOvervoltage = config.overvoltage != CommonConfig.Overvoltage.IGNORE;
		List<EnergyNetSolver.Overvoltage> overvoltages = new ArrayList<>(0);
		List<BlockPos> burnt = new ArrayList<>(0);
		Set<BlockPos> carrying = new HashSet<>();
		for (Net net : nets) {
			EnergyNetSolver.TickResult result = net.solver.tick(checkOvervoltage, config.overvoltage == CommonConfig.Overvoltage.SWITCH_OFF, config.cableBurn);
			net.last = result;
			overvoltages.addAll(result.overvoltages);
			for (int cable : result.burntCables) {
				burnt.add(net.cables.get(cable));
			}
			for (int cable : result.carried) {
				carrying.add(net.cables.get(cable));
			}
		}
		// detector cables light up while energy passes them
		if (!carrying.equals(detecting)) {
			Set<BlockPos> changed = new HashSet<>(carrying);
			changed.addAll(detecting);
			for (BlockPos pos : changed) {
				BlockState state = level.getBlockState(pos);
				if (state.getBlock() instanceof SwitchedCableBlock && state.getValue(SwitchedCableBlock.POWERED) != carrying.contains(pos)) {
					level.setBlock(pos, state.setValue(SwitchedCableBlock.POWERED, carrying.contains(pos)), Block.UPDATE_ALL);
				}
			}
			detecting = carrying;
		}
		// World changes happen after the distribution, never while iterating the nets.
		for (BlockPos pos : burnt) {
			burnCable(pos);
		}
		for (EnergyNetSolver.Overvoltage overvoltage : overvoltages) {
			overvoltage.sink().onOvervoltage(overvoltage.packet());
		}
	}

	private void burnCable(BlockPos pos) {
		if (level.getBlockState(pos).getBlock() instanceof CableBlock) {
			level.removeBlock(pos, false);
			level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.8F, 1.0F);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.2, 0.2, 0.2, 0.01);
			version++;
		}
	}

	private void rebuild() {
		builtVersion = version;
		nets.clear();
		grids = null;
		Set<BlockPos> covered = new HashSet<>();
		for (BlockPos pos : List.copyOf(sources)) {
			if (covered.contains(pos)) {
				continue;
			}
			if (!level.isLoaded(pos) || level.getBlockEntity(pos) == null) {
				sources.remove(pos);
				continue;
			}
			Net net = build(pos, covered);
			if (net != null) {
				nets.add(net);
			}
		}
	}

	/** Everything reachable from one source over cables, including the other sides of sources found on the way. */
	private Net build(BlockPos start, Set<BlockPos> covered) {
		Search search = new Search(covered);
		search.attach(start);
		while (!search.queue.isEmpty()) {
			search.cable(search.queue.poll());
		}
		return search.builder.isEmpty() ? null : new Net(search.builder.build(EnergyNets::isRelay), search.cables, search.endpoints);
	}

	private final class Search {
		final EnergyNetSolver.Builder builder = new EnergyNetSolver.Builder();
		final Map<BlockPos, Integer> cableIndex = new HashMap<>();
		final List<BlockPos> cables = new ArrayList<>();
		final ArrayDeque<BlockPos> queue = new ArrayDeque<>();
		final Map<BlockPos, Object> foreignOwners = new HashMap<>();
		final Set<BlockPos> covered;
		/** Blocks other than cables. */
		final Set<BlockPos> endpoints = new HashSet<>();

		Search(Set<BlockPos> covered) {
			this.covered = covered;
		}

		/** Connects every face of the source at {@code pos}, and of the {@link EnergyPort}s that extend it. */
		void attach(BlockPos pos) {
			if (!covered.add(pos.immutable())) {
				return;
			}
			endpoints.add(pos.immutable());
			for (Direction direction : Direction.values()) {
				EnergySource source = findSource(pos, direction, foreignOwners);
				BlockPos neighbor = pos.relative(direction);
				if (source == null || !level.isLoaded(neighbor)) {
					continue;
				}
				BlockState neighborState = level.getBlockState(neighbor);
				Block block = neighborState.getBlock();
				if (block instanceof CableBlock cable) {
					if (cable.conducts(neighborState)) {
						Integer index = cableIndex.get(neighbor);
						builder.source(index == null ? add(neighbor, cable) : index, source);
					}
				} else if (block instanceof EnergyPort) {
					attach(neighbor);
				} else if (!(source instanceof ForeignSource)) { // foreign generators feed the blocks they touch themselves
					EnergySink sink = findSink(neighbor, direction.getOpposite(), foreignOwners);
					if (sink != null) {
						builder.direct(source, sink);
						endpoints.add(neighbor);
					}
				}
			}
		}

		void cable(BlockPos pos) {
			int index = cableIndex.get(pos);
			for (Direction direction : Direction.values()) {
				BlockPos neighbor = pos.relative(direction);
				if (!level.isLoaded(neighbor)) {
					continue;
				}
				BlockState state = level.getBlockState(neighbor);
				if (state.getBlock() instanceof CableBlock cable) {
					if (!cable.conducts(state)) {
						continue;
					}
					Integer existing = cableIndex.get(neighbor);
					if (existing == null) {
						builder.connect(index, add(neighbor, cable));
					} else if (existing > index) {
						builder.connect(index, existing);
					}
					continue;
				}
				if (!state.hasBlockEntity() && !(state.getBlock() instanceof EnergyPort)) {
					continue;
				}
				Direction face = direction.getOpposite();
				EnergySink sink = findSink(neighbor, face, foreignOwners);
				if (sink != null) {
					builder.sink(index, sink);
					endpoints.add(neighbor);
				}
				EnergySource source = findSource(neighbor, face, foreignOwners);
				if (source != null) {
					builder.source(index, source);
					attach(source.owner() instanceof BlockEntity owner ? owner.getBlockPos() : neighbor);
				}
			}
		}

		private int add(BlockPos pos, CableBlock cable) {
			int index = addCable(builder, cables, queue, pos, cable);
			cableIndex.put(pos.immutable(), index);
			return index;
		}
	}

	private static int addCable(EnergyNetSolver.Builder builder, List<BlockPos> cables, ArrayDeque<BlockPos> queue, BlockPos pos,
			CableBlock cable) {
		BlockPos immutable = pos.immutable();
		cables.add(immutable);
		queue.add(immutable);
		int index = builder.cable(cable.lossMilli(), cable.capacity());
		if (cable instanceof SwitchedCableBlock switched && switched.kind() == SwitchedCableBlock.Kind.DETECTOR) {
			builder.watch(index);
		}
		return index;
	}

	/** Our sink on that face, or a Team Reborn storage of another mod wrapped as a sink. */
	private EnergySink findSink(BlockPos pos, Direction face, Map<BlockPos, Object> foreignOwners) {
		EnergySink sink = EnergyApi.SINK.find(level, pos, face);
		if (sink != null) {
			return sink;
		}
		BlockState state = level.getBlockState(pos);
		Block block = state.getBlock();
		if (HeMiCraft.MOD_ID.equals(BuiltInRegistries.BLOCK.getKey(block).getNamespace())) {
			return null;
		}
		EnergyStorage storage = EnergyStorage.SIDED.find(level, pos, face);
		if (storage == null || !storage.supportsInsertion()) {
			return null;
		}
		Object owner = foreignOwners.computeIfAbsent(pos.immutable(), p -> new Object());
		return new ForeignSink(storage, owner);
	}

	/** Our source on that face, or an extract-only Team Reborn storage of another mod wrapped as a source. */
	private EnergySource findSource(BlockPos pos, Direction face, Map<BlockPos, Object> foreignOwners) {
		EnergySource source = EnergyApi.SOURCE.find(level, pos, face);
		if (source != null) {
			return source;
		}
		EnergyStorage storage = EnergyStorage.SIDED.find(level, pos, face);
		if (storage == null || !isForeignSource(level.getBlockState(pos), storage)) {
			return null;
		}
		return new ForeignSource(storage, foreignOwners.computeIfAbsent(pos.immutable(), p -> new Object()));
	}

	private static boolean isForeignSource(BlockState state, EnergyStorage storage) {
		return !HeMiCraft.MOD_ID.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace())
			&& storage.supportsExtraction() && !storage.supportsInsertion();
	}

	static final class Net {
		final EnergyNetSolver solver;
		final List<BlockPos> cables;
		final Set<BlockPos> endpoints;
		EnergyNetSolver.TickResult last = new EnergyNetSolver.TickResult();

		Net(EnergyNetSolver solver, List<BlockPos> cables, Set<BlockPos> endpoints) {
			this.solver = solver;
			this.cables = cables;
			this.endpoints = endpoints;
		}
	}
}

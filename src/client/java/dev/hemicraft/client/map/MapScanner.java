package dev.hemicraft.client.map;

import java.util.ArrayDeque;
import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;

/** Draws loaded chunks, and the caves the player can walk to, into the map. */
final class MapScanner {
	/** Time for new chunks per tick. */
	private static final long BUDGET_NANOS = 2_000_000;
	/** Chunks around the player that are looked at again and again for changes. */
	private static final int WATCH = 5;
	private static final int CAVE_RADIUS = 40;
	private static final int CAVE_HEIGHT = 12;
	private static final int CAVE_CELLS = 30_000;
	/** The Nether is one huge cave. */
	private static final int NETHER_CELLS = 90_000;
	static final int CAVE_LAYER = 16;
	private static final int WALL = 0xFF34343C;
	private static final int CAVE_WIDTH = CAVE_RADIUS * 2 + 1;

	private final BlockTones tones = new BlockTones();
	private final Set<Long> queue = new LinkedHashSet<>();
	private final BitSet seen = new BitSet();
	private final Set<Long> drawn = new HashSet<>();
	private final ArrayDeque<BlockPos> open = new ArrayDeque<>();
	private final Map<Integer, String> layers = new HashMap<>();
	private BlockPos start = BlockPos.ZERO;
	private int cells;
	private int watched;

	void enqueue(int chunkX, int chunkZ) {
		queue.add(ChunkPos.pack(chunkX, chunkZ));
		queue.add(ChunkPos.pack(chunkX, chunkZ + 1)); // its first row is shaded by this chunk
	}

	void clear() {
		queue.clear();
		open.clear();
	}

	void tick(MapStore store, ClientLevel level, LocalPlayer player) {
		tones.refresh();
		int width = WATCH * 2 + 1;
		watched = (watched + 1) % (width * width);
		queue.add(ChunkPos.pack(player.chunkPosition().x() + watched % width - WATCH, player.chunkPosition().z() + watched / width - WATCH));
		long end = System.nanoTime() + BUDGET_NANOS;
		while (!queue.isEmpty() && System.nanoTime() < end) {
			long next = queue.iterator().next();
			queue.remove(next);
			LevelChunk chunk = chunk(level, ChunkPos.getX(next), ChunkPos.getZ(next));
			if (chunk != null) {
				surface(store, level, chunk);
			}
		}
	}

	private static LevelChunk chunk(ClientLevel level, int x, int z) {
		return level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false) instanceof LevelChunk chunk && !chunk.isEmpty() ? chunk : null;
	}

	private void surface(MapStore store, ClientLevel level, LevelChunk chunk) {
		int minX = chunk.getPos().getMinBlockX();
		int minZ = chunk.getPos().getMinBlockZ();
		LevelChunk north = chunk(level, chunk.getPos().x(), chunk.getPos().z() - 1);
		MapRegion region = store.region(MapStore.layer(level, MapStore.SURFACE), minX, minZ, true);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int x = minX; x < minX + 16; x++) {
			int before = north == null ? Integer.MIN_VALUE : top(level, north, pos.set(x, 0, minZ - 1));
			for (int z = minZ; z < minZ + 16; z++) {
				int y = top(level, chunk, pos.set(x, 0, z));
				region.set(x, z, column(level, chunk, pos, before == Integer.MIN_VALUE ? y : before));
				before = y;
			}
		}
	}

	/** Moves {@code pos} to the highest block the map shows and returns its height. */
	private int top(ClientLevel level, LevelChunk chunk, BlockPos.MutableBlockPos pos) {
		int y = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, pos.getX(), pos.getZ());
		while (y > level.getMinY() && !tones.visible(chunk.getBlockState(pos.setY(y)))) {
			y--;
		}
		return y;
	}

	private int column(ClientLevel level, LevelChunk chunk, BlockPos.MutableBlockPos pos, int northY) {
		BlockState state = chunk.getBlockState(pos);
		int color = tones.color(level, state, pos);
		if (color == 0) {
			return 0xFF101018; // the void
		}
		int y = pos.getY();
		if (!state.getFluidState().isEmpty() && BlockTones.open(level, state, pos)) {
			int depth = 0;
			while (depth < 24 && pos.getY() > level.getMinY() && BlockTones.open(level, chunk.getBlockState(pos.move(Direction.DOWN)), pos)) {
				depth++;
			}
			int ground = tones.color(level, chunk.getBlockState(pos), pos);
			return ground == 0 ? color : BlockTones.mix(color, BlockTones.shade(ground, 0.8), Math.min(0.92, 0.55 + depth * 0.04));
		}
		return BlockTones.shade(color, 1 + Math.clamp((y - northY) * 0.09, -0.3, 0.22));
	}

	boolean exploring() {
		return !open.isEmpty();
	}

	void explore(BlockPos from) {
		start = from;
		cells = 0;
		seen.clear();
		drawn.clear();
		layers.clear();
		open.clear();
		open.add(from);
	}

	/**
	 * The floor of every place the player could walk or fly to from the start, a part of it per tick. Nothing behind solid
	 * rock is shown, so the map gives no ores or hidden caves away.
	 */
	void caves(MapStore store, ClientLevel level) {
		int height = CAVE_HEIGHT * 2 + 1;
		int limit = level.dimensionType().hasCeiling() ? NETHER_CELLS : CAVE_CELLS;
		long end = System.nanoTime() + BUDGET_NANOS;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (; !open.isEmpty() && ((cells & 63) != 0 || System.nanoTime() < end); cells++) {
			if (cells >= limit) {
				open.clear();
				return;
			}
			BlockPos at = open.poll();
			for (Direction side : Direction.values()) {
				pos.setWithOffset(at, side);
				int dx = pos.getX() - start.getX() + CAVE_RADIUS;
				int dy = pos.getY() - start.getY() + CAVE_HEIGHT;
				int dz = pos.getZ() - start.getZ() + CAVE_RADIUS;
				if (dx < 0 || dy < 0 || dz < 0 || dx >= CAVE_WIDTH || dy >= height || dz >= CAVE_WIDTH || !level.hasChunkAt(pos)) {
					continue;
				}
				BlockState state = level.getBlockState(pos);
				boolean passable = BlockTones.open(level, state, pos);
				String layer = layers.computeIfAbsent(Math.floorDiv(side == Direction.DOWN ? pos.getY() + 1 : pos.getY(), CAVE_LAYER),
					index -> MapStore.layer(level, "cave" + index));
				if (passable) {
					int cell = (dy * CAVE_WIDTH + dz) * CAVE_WIDTH + dx;
					if (!seen.get(cell)) {
						seen.set(cell);
						if (!state.getFluidState().is(FluidTags.LAVA)) { // nobody looks for a way under a lava lake
							open.add(pos.immutable());
						}
					}
					if (!state.getFluidState().isEmpty() && drawn.add(column(pos, layer))) {
						store.region(layer, pos.getX(), pos.getZ(), true).set(pos.getX(), pos.getZ(), tones.color(level, state, pos));
					}
				} else if (side == Direction.DOWN) {
					int color = tones.color(level, state, pos);
					if (color != 0 && drawn.add(column(pos, layer))) {
						int floor = Math.floorMod(pos.getY() + 1, CAVE_LAYER);
						store.region(layer, pos.getX(), pos.getZ(), true).set(pos.getX(), pos.getZ(), BlockTones.shade(color, 0.75 + floor * 0.03));
					}
				} else if (side.getAxis().isHorizontal()) {
					MapRegion region = store.region(layer, pos.getX(), pos.getZ(), true);
					if (region.get(pos.getX(), pos.getZ()) == 0) {
						region.set(pos.getX(), pos.getZ(), WALL);
					}
				}
			}
		}
	}

	private static long column(BlockPos pos, String layer) {
		return BlockPos.asLong(pos.getX(), layer.hashCode() & 1023, pos.getZ());
	}
}

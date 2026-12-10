package dev.hemicraft.datagen.ruins;

import java.util.HashMap;
import java.util.Map;
import java.util.function.DoubleUnaryOperator;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.FrontAndTop;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.JigsawBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.storage.loot.LootTable;

/** A building drawn block by block and saved as a structure template. Cells never drawn leave the terrain alone. */
final class Plan {
	final int width;
	final int height;
	final int depth;
	final RandomSource random;
	private final long seed;
	private int px;
	private int py;
	private int pz;
	private final BlockState[] cells;
	private final Map<BlockPos, CompoundTag> data = new HashMap<>();
	/** Cells that weathering leaves alone: the load-bearing steel of towers and the like. */
	private final java.util.Set<BlockPos> sound = new java.util.HashSet<>();
	/** Whether a tree may grow on the plot; not inside towers. */
	boolean trees = true;

	Plan(int width, int height, int depth, long seed) {
		this.width = width;
		this.height = height;
		this.depth = depth;
		this.seed = seed;
		this.random = RandomSource.create(seed);
		this.cells = new BlockState[width * height * depth];
	}

	boolean inside(int x, int y, int z) {
		return x >= 0 && y >= 0 && z >= 0 && x < width && y < height && z < depth;
	}

	BlockState get(int x, int y, int z) {
		return inside(x, y, z) ? cells[(y * depth + z) * width + x] : null;
	}

	boolean solid(int x, int y, int z) {
		BlockState state = get(x, y, z);
		return state != null && !state.isAir();
	}

	void set(int x, int y, int z, BlockState state) {
		if (inside(x, y, z)) {
			cells[(y * depth + z) * width + x] = state;
			data.remove(new BlockPos(x, y, z));
		}
	}

	void set(int x, int y, int z, Block block) {
		set(x, y, z, block.defaultBlockState());
	}

	void set(int x, int y, int z, Supplier<BlockState> state) {
		move(x, y, z);
		set(x, y, z, state.get());
	}

	/** Tells {@link #patch} where the next block goes. */
	void move(int x, int y, int z) {
		px = x;
		py = y;
		pz = z;
	}

	/** Where the block being chosen goes. */
	int[] at() {
		return new int[]{px, py, pz};
	}

	/** 0 to 1, alike for blocks close to each other: materials change in patches. */
	double patch() {
		return noise(px / 2.6, py / 2.6, pz / 2.6, 1) * 0.85 + random.nextDouble() * 0.15;
	}

	/** Smooth noise from 0 to 1, different in every plan. */
	double noise(double x, double y, double z, int salt) {
		int ix = (int) Math.floor(x);
		int iy = (int) Math.floor(y);
		int iz = (int) Math.floor(z);
		double value = 0;
		for (int corner = 0; corner < 8; corner++) {
			int cx = corner & 1;
			int cy = corner >> 1 & 1;
			int cz = corner >> 2;
			double weight = fade(cx == 0 ? 1 - (x - ix) : x - ix) * fade(cy == 0 ? 1 - (y - iy) : y - iy) * fade(cz == 0 ? 1 - (z - iz) : z - iz);
			long hash = (seed + salt) * 0x9E3779B97F4A7C15L ^ (ix + cx) * 73856093L ^ (iy + cy) * 19349663L ^ (iz + cz) * 83492791L;
			hash = (hash ^ hash >>> 31) * 0xBF58476D1CE4E5B9L;
			value += weight * ((hash >>> 40) / (double) (1 << 24));
		}
		return value;
	}

	private static double fade(double t) {
		return t * t * (3 - 2 * t);
	}

	interface Cell {
		void accept(int x, int y, int z);
	}

	void forEach(Cell cell) {
		for (int y = 0; y < height; y++) {
			for (int z = 0; z < depth; z++) {
				for (int x = 0; x < width; x++) {
					cell.accept(x, y, z);
				}
			}
		}
	}

	/** Chests, spawners and connectors stay where they are. */
	boolean fixed(int x, int y, int z) {
		BlockPos pos = new BlockPos(x, y, z);
		return data.containsKey(pos) || sound.contains(pos);
	}

	/** Marks every non-air cell of a box as {@link #fixed}. */
	void keep(int x0, int y0, int z0, int x1, int y1, int z1) {
		for (BlockPos pos : BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1)) {
			if (solid(pos.getX(), pos.getY(), pos.getZ())) {
				sound.add(pos.immutable());
			}
		}
	}

	/** A round wall; the radius depends on the height. */
	void tube(double cx, double cz, int y0, int y1, DoubleUnaryOperator radius, double thickness, Supplier<BlockState> wall, Supplier<BlockState> inside) {
		forEach((x, y, z) -> {
			double distance = Math.hypot(x - cx, z - cz);
			double r = y < y0 || y > y1 ? -1 : radius.applyAsDouble(y);
			if (distance <= r) {
				set(x, y, z, distance > r - thickness ? wall : inside);
			}
		});
	}

	void box(int x0, int y0, int z0, int x1, int y1, int z1, Supplier<BlockState> state) {
		for (int y = y0; y <= y1; y++) {
			for (int z = z0; z <= z1; z++) {
				for (int x = x0; x <= x1; x++) {
					set(x, y, z, state);
				}
			}
		}
	}

	void box(int x0, int y0, int z0, int x1, int y1, int z1, Block block) {
		box(x0, y0, z0, x1, y1, z1, block::defaultBlockState);
	}

	/** The four sides of a box. */
	void walls(int x0, int y0, int z0, int x1, int y1, int z1, Supplier<BlockState> state) {
		box(x0, y0, z0, x1, y1, z0, state);
		box(x0, y0, z1, x1, y1, z1, state);
		box(x0, y0, z0, x0, y1, z1, state);
		box(x1, y0, z0, x1, y1, z1, state);
	}

	void chest(int x, int y, int z, Direction facing, ResourceKey<LootTable> loot) {
		set(x, y, z, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing));
		loot(x, y, z, "minecraft:chest", loot);
	}

	void barrel(int x, int y, int z, ResourceKey<LootTable> loot) {
		set(x, y, z, Blocks.BARREL.defaultBlockState().setValue(net.minecraft.world.level.block.BarrelBlock.FACING, Direction.UP));
		loot(x, y, z, "minecraft:barrel", loot);
	}

	private void loot(int x, int y, int z, String id, ResourceKey<LootTable> loot) {
		CompoundTag tag = new CompoundTag();
		tag.putString("id", id);
		tag.putString("LootTable", loot.identifier().toString());
		data.put(new BlockPos(x, y, z), tag);
	}

	/** A jigsaw block: attaches a piece of {@code pool} whose connector has the same name. */
	void connector(int x, int y, int z, Direction facing, String name, String pool, String finalState, int priority) {
		connector(x, y, z, facing, name, name, pool, finalState, priority);
	}

	void connector(int x, int y, int z, Direction facing, String name, String target, String pool, String finalState, int priority) {
		set(x, y, z, Blocks.JIGSAW.defaultBlockState().setValue(JigsawBlock.ORIENTATION, FrontAndTop.fromFrontAndTop(facing, Direction.UP)));
		CompoundTag tag = new CompoundTag();
		tag.putString("id", "minecraft:jigsaw");
		tag.putString("name", name.indexOf(':') < 0 ? "hemicraft:" + name : name);
		tag.putString("target", target.indexOf(':') < 0 ? "hemicraft:" + target : target);
		tag.putString("pool", pool.indexOf(':') < 0 ? "hemicraft:ruins/" + pool : pool);
		tag.putString("final_state", finalState);
		tag.putString("joint", "aligned");
		tag.putInt("placement_priority", priority);
		tag.putInt("selection_priority", priority);
		data.put(new BlockPos(x, y, z), tag);
	}

	void spawner(int x, int y, int z, String entity) {
		set(x, y, z, Blocks.SPAWNER);
		CompoundTag mob = new CompoundTag();
		mob.putString("id", entity);
		CompoundTag spawn = new CompoundTag();
		spawn.put("entity", mob);
		CompoundTag tag = new CompoundTag();
		tag.putString("id", "minecraft:mob_spawner");
		tag.put("SpawnData", spawn);
		data.put(new BlockPos(x, y, z), tag);
	}

	/** Knocks a ragged hole around a point; some of it lies below as rubble. Nothing under {@code floor} is touched. */
	void collapse(int cx, int cy, int cz, double radius, int floor) {
		for (int x = 0; x < width; x++) {
			for (int z = 0; z < depth; z++) {
				int rubble = 0;
				BlockState piece = null;
				for (int y = Math.max(floor + 1, 0); y < height; y++) {
					double distance = Math.sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy) + (z - cz) * (z - cz)) + random.nextDouble() * 2 - 1;
					BlockState state = get(x, y, z);
					if (distance < radius && state != null && !state.isAir() && !fixed(x, y, z)) {
						set(x, y, z, Blocks.AIR);
						piece = state;
						rubble++;
					}
				}
				if (rubble > 0 && random.nextInt(3) == 0 && solid(x, floor, z) && !solid(x, floor + 1, z)) {
					boolean full = piece.isSolidRender();
					set(x, floor + 1, z, full && random.nextBoolean() ? piece : Blocks.GRAVEL.defaultBlockState());
				}
			}
		}
	}

	/** Hangs vines on outer and inner walls. */
	void vines(int share) {
		for (int y = 1; y < height; y++) {
			for (int z = 0; z < depth; z++) {
				for (int x = 0; x < width; x++) {
					if (solid(x, y, z) || get(x, y, z) == null && y == 1) {
						continue;
					}
					for (Direction side : Direction.Plane.HORIZONTAL) {
						BlockState wall = get(x + side.getStepX(), y, z + side.getStepZ());
						if (wall != null && wall.isSolidRender() && !wall.is(Blocks.VINE) && random.nextInt(100) < share) {
							for (int down = y; down > Math.max(0, y - 1 - random.nextInt(4)); down--) {
								BlockState behind = get(x + side.getStepX(), down, z + side.getStepZ());
								if (solid(x, down, z) || behind == null || !behind.isSolidRender()) {
									break;
								}
								set(x, down, z, Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(side), true));
							}
							break;
						}
					}
				}
			}
		}
	}

	private BlockState connected(int x, int y, int z) {
		BlockState state = get(x, y, z);
		if (!(state.getBlock() instanceof CrossCollisionBlock)) {
			return state;
		}
		for (Direction side : Direction.Plane.HORIZONTAL) {
			BlockState next = get(x + side.getStepX(), y, z + side.getStepZ());
			BooleanProperty property = net.minecraft.world.level.block.PipeBlock.PROPERTY_BY_DIRECTION.get(side);
			state = state.setValue(property, next != null && (next.isSolidRender() || next.getBlock() instanceof CrossCollisionBlock));
		}
		return state;
	}

	/** The template in the format of structure files. */
	CompoundTag save() {
		ListTag blocks = new ListTag();
		ListTag palette = new ListTag();
		Map<BlockState, Integer> ids = new HashMap<>();
		for (int y = 0; y < height; y++) {
			for (int z = 0; z < depth; z++) {
				for (int x = 0; x < width; x++) {
					if (get(x, y, z) == null) {
						continue;
					}
					BlockState state = connected(x, y, z);
					int id = ids.computeIfAbsent(state, s -> {
						palette.add(NbtUtils.writeBlockState(s));
						return ids.size();
					});
					CompoundTag block = new CompoundTag();
					block.put("pos", ints(x, y, z));
					block.putInt("state", id);
					CompoundTag extra = data.get(new BlockPos(x, y, z));
					if (extra != null) {
						block.put("nbt", extra);
					}
					blocks.add(block);
				}
			}
		}
		CompoundTag tag = new CompoundTag();
		tag.put("blocks", blocks);
		tag.put("palette", palette);
		tag.put("entities", new ListTag());
		tag.put("size", ints(width, height, depth));
		return NbtUtils.addCurrentDataVersion(tag);
	}

	private static ListTag ints(int... values) {
		ListTag list = new ListTag();
		for (int value : values) {
			list.add(IntTag.valueOf(value));
		}
		return list;
	}
}

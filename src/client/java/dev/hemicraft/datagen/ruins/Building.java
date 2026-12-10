package dev.hemicraft.datagen.ruins;

import dev.hemicraft.worldgen.RuinContent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

/** A house of several wings that grow into each other, each with its own height and roof. */
final class Building {
	enum Roof { GABLE, SHED, FLAT, SAW, ARCH }

	record Wing(int x0, int z0, int x1, int z1, int storeys, int storey, Roof roof) {
		int top() {
			return storeys * storey;
		}

		boolean covers(int x, int y, int z) {
			return x >= x0 && x <= x1 && z >= z0 && z <= z1 && y <= top();
		}

		boolean hollow(int x, int y, int z) {
			return x > x0 && x < x1 && z > z0 && z < z1 && y <= top();
		}
	}

	private final Plan plan;
	private final Supplier<BlockState> wall;
	private final Block trim;
	private final Block roof;
	final List<Wing> wings = new ArrayList<>();

	Building(Plan plan, Supplier<BlockState> wall, Block trim, Block roof) {
		this.plan = plan;
		this.wall = wall;
		this.trim = trim;
		this.roof = roof;
	}

	/** Walls, frame and roof of a random town house. */
	static Building townHouse(Plan plan) {
		Block[] roofs = {Blocks.DEEPSLATE_TILES, Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_PLANKS, Blocks.CUT_COPPER.weathering().weathered(),
			Blocks.BRICKS, Blocks.MUD_BRICKS};
		Block roof = roofs[plan.random.nextInt(roofs.length)];
		return switch (plan.random.nextInt(5)) {
			case 0 -> new Building(plan, () -> RuinPlans.mix(plan, Blocks.MUD_BRICKS, Blocks.PACKED_MUD), Blocks.SPRUCE_LOG, roof);
			case 1 -> new Building(plan, () -> RuinPlans.oldStone(plan), Blocks.STONE_BRICKS, roof);
			case 2 -> new Building(plan, () -> RuinPlans.mix(plan, Blocks.DYED_TERRACOTTA.pick(DyeColor.WHITE), Blocks.BRICKS), Blocks.DARK_OAK_LOG, roof);
			default -> new Building(plan, () -> RuinPlans.brick(plan), Blocks.BRICKS, roof);
		};
	}

	void add(int x0, int z0, int x1, int z1, int storeys, int storey, Roof roof) {
		wings.add(new Wing(x0, z0, x1, z1, storeys, storey, roof));
	}

	void draw(Supplier<BlockState> floor) {
		for (Wing w : wings) {
			plan.box(w.x0, 0, w.z0, w.x1, 0, w.z1, floor);
			plan.walls(w.x0, 1, w.z0, w.x1, w.top(), w.z1, wall);
			for (int x : new int[]{w.x0, w.x1}) {
				for (int z : new int[]{w.z0, w.z1}) {
					plan.box(x, 1, z, x, w.top(), z, trim);
				}
			}
		}
		for (Wing w : wings) {
			plan.box(w.x0 + 1, 1, w.z0 + 1, w.x1 - 1, w.top(), w.z1 - 1, Blocks.AIR);
		}
		for (Wing w : wings) {
			for (int s = 1; s < w.storeys; s++) {
				plan.box(w.x0 + 1, s * w.storey, w.z0 + 1, w.x1 - 1, s * w.storey, w.z1 - 1, Blocks.SPRUCE_PLANKS);
			}
			windows(w);
		}
		wings.forEach(this::roof);
		Wing main = wings.getFirst();
		if (main.storeys > 1) {
			for (int y = 1; y <= (main.storeys - 1) * main.storey; y++) {
				plan.set(main.x1 - 1, y, main.z1 - 1, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST));
			}
		}
	}

	private boolean open(int x, int y, int z) {
		return !plan.solid(x, y, z);
	}

	private void windows(Wing w) {
		int step = 2 + plan.random.nextInt(2);
		for (int s = 0; s < w.storeys; s++) {
			for (int high = 0; high <= (w.storey > 4 ? 2 : plan.random.nextInt(2)); high++) {
				int y = s * w.storey + 2 + high;
				for (int x = w.x0 + 2; x < w.x1 - 1; x += step) {
					window(x, y, w.z0, 0, 1);
					window(x, y, w.z1, 0, 1);
				}
				for (int z = w.z0 + 2; z < w.z1 - 1; z += step) {
					window(w.x0, y, z, 1, 0);
					window(w.x1, y, z, 1, 0);
				}
			}
		}
	}

	private void window(int x, int y, int z, int dx, int dz) {
		if (plan.solid(x, y, z) && open(x + dx, y, z + dz) && open(x - dx, y, z - dz)) {
			plan.set(x, y, z, plan.random.nextInt(3) == 0 ? Blocks.AIR : Blocks.GLASS_PANE);
		}
	}

	/** Roofs never reach into another wing. */
	private void tile(Wing w, int x, int y, int z, BlockState state) {
		for (Wing other : wings) {
			if (other != w && other.covers(x, y, z)) {
				return;
			}
		}
		plan.set(x, y, z, state);
	}

	private void fill(Wing w, int x, int z, int y0, int y1) {
		for (int y = y0; y <= y1; y++) {
			plan.move(x, y, z);
			tile(w, x, y, z, wall.get());
		}
	}

	private BlockState slab(SlabType type) {
		return Aging.shape(roof, "slab").defaultBlockState().setValue(SlabBlock.TYPE, type);
	}

	private void roof(Wing w) {
		int top = w.top() + 1;
		switch (w.roof) {
			case FLAT -> {
				for (int x = w.x0; x <= w.x1; x++) {
					for (int z = w.z0; z <= w.z1; z++) {
						boolean edge = x == w.x0 || x == w.x1 || z == w.z0 || z == w.z1;
						tile(w, x, top, z, roof.defaultBlockState());
						if (edge && plan.noise(x / 2.0, 1, z / 2.0, 5) > 0.42) {
							tile(w, x, top + 1, z, slab(SlabType.BOTTOM));
						}
					}
				}
			}
			case GABLE -> gable(w, top);
			case SHED -> {
				for (int x = w.x0; x <= w.x1; x++) {
					for (int z = w.z0; z <= w.z1; z++) {
						int h = z - w.z0;
						if (x == w.x0 || x == w.x1 || z == w.z1) {
							fill(w, x, z, top, top + h / 2 - 1);
						}
						tile(w, x, top + h / 2, z, slab(h % 2 == 0 ? SlabType.BOTTOM : SlabType.TOP));
					}
				}
			}
			case SAW -> {
				for (int x = w.x0; x <= w.x1; x++) {
					int h = (x - w.x0) % 6;
					for (int z = w.z0; z <= w.z1; z++) {
						if (z == w.z0 || z == w.z1) {
							fill(w, x, z, top, top + h / 2 - 1);
						} else if (h == 5 || x == w.x1) {
							for (int y = top; y < top + h / 2; y++) {
								tile(w, x, y, z, Blocks.GLASS.defaultBlockState());
							}
						}
						tile(w, x, top + h / 2, z, slab(h % 2 == 0 ? SlabType.BOTTOM : SlabType.TOP));
					}
				}
			}
			case ARCH -> {
				double span = w.z1 - w.z0;
				for (int z = w.z0; z <= w.z1; z++) {
					int rise = (int) Math.round(Math.sin((z - w.z0) / span * Math.PI) * span / 3.2);
					for (int x = w.x0; x <= w.x1; x++) {
						if (x == w.x0 || x == w.x1) {
							fill(w, x, z, top, top + rise - 1);
						}
						tile(w, x, top + rise, z, (x - w.x0) % 5 == 2 ? Blocks.GLASS.defaultBlockState() : roof.defaultBlockState());
					}
				}
			}
		}
	}

	private void gable(Wing w, int top) {
		boolean alongX = w.x1 - w.x0 >= w.z1 - w.z0;
		int s0 = alongX ? w.z0 : w.x0;
		int s1 = alongX ? w.z1 : w.x1;
		int a0 = alongX ? w.x0 : w.z0;
		int a1 = alongX ? w.x1 : w.z1;
		Block stairs = Aging.shape(roof, "stairs");
		for (int i = -1; s0 + i <= s1 - i; i++) {
			for (int a = a0; a <= a1; a++) {
				for (int side = 0; side < 2; side++) {
					int s = side == 0 ? s0 + i : s1 - i;
					int x = alongX ? a : s;
					int z = alongX ? s : a;
					if (i > 0 && (a == a0 || a == a1)) {
						fill(w, x, z, top, top + i - 1);
					}
					Direction up = alongX ? side == 0 ? Direction.SOUTH : Direction.NORTH : side == 0 ? Direction.EAST : Direction.WEST;
					tile(w, x, top + i, z, s0 + i == s1 - i ? slab(SlabType.BOTTOM) : stairs.defaultBlockState().setValue(StairBlock.FACING, up));
				}
			}
		}
	}

	/** A door in the front wall of the wing at {@code x}, and the path to it. */
	void door(int x, int width, int height, Supplier<BlockState> path) {
		int wallZ = wings.stream().filter(w -> x > w.x0 && x < w.x1).mapToInt(Wing::z0).min().orElseThrow();
		plan.box(x - width / 2, 1, 0, x + width / 2, height, wallZ, Blocks.AIR);
		plan.box(x - width / 2, 0, 0, x + width / 2, 0, wallZ, path);
	}

	/** Puts something against a wall on a random storey. */
	void furnish(int pieces, Block... things) {
		for (int i = 0; i < pieces * 4 && pieces > 0; i++) {
			int[] at = corner();
			if (at != null) {
				plan.set(at[0], at[1], at[2], things[plan.random.nextInt(things.length)]);
				pieces--;
			}
		}
	}

	/** A free place on a floor next to a wall, away from the middle; null when there was none. */
	int[] corner() {
		Wing w = wings.get(plan.random.nextInt(wings.size()));
		int y = plan.random.nextInt(w.storeys) * w.storey + 1;
		int x = w.x0 + 1 + plan.random.nextInt(w.x1 - w.x0 - 1);
		int z = plan.random.nextBoolean() ? w.z1 - 1 : w.z0 + 1;
		return open(x, y, z) && plan.solid(x, y - 1, z) && plan.solid(x, y, z == w.z1 - 1 ? z + 1 : z - 1) ? new int[]{x, y, z} : null;
	}
}

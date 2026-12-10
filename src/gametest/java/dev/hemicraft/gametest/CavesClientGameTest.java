package dev.hemicraft.gametest;

import java.util.Arrays;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/** Measures the caves of a normal world (ADR-0037): there must be plenty of them, and hardly any as high as a cavern. */
public final class CavesClientGameTest implements FabricClientGameTest {
	private static final int CHUNKS = 12;
	private static final int BOTTOM = -56;
	private static final int TOP = 40;

	/** Share of the rock that is hollow, heights of the hollows at sampled columns, and somewhere to stand in one. */
	private record Caves(double share, int[] heights, BlockPos inside) {
		int percentile(double p) {
			return heights[(int) ((heights.length - 1) * p)];
		}
	}

	@Override
	@SuppressWarnings("try")
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext singleplayer = context.worldBuilder().setUseConsistentSettings(false)
				.adjustSettings(creator -> {
					creator.setSeed("unified");
					creator.setAllowCommands(true);
				}).create()) {
			context.waitFor(client -> client.level != null && client.player != null);
			Caves caves = singleplayer.getServer().computeOnServer(server -> measure(server.overworld()));
			System.out.printf("CAVES hollow %.2f %%, height median %d, 90%% %d, 99%% %d, max %d%n", caves.share * 100,
				caves.percentile(0.5), caves.percentile(0.9), caves.percentile(0.99), caves.percentile(1));
			singleplayer.getServer().runCommand("gamemode spectator @a");
			singleplayer.getServer().runCommand("effect give @a night_vision 600 0 true");
			BlockPos at = caves.inside;
			for (int turn = 0; turn < 4; turn++) {
				singleplayer.getServer().runCommand("tp @a " + (at.getX() + 0.5) + " " + at.getY() + " " + (at.getZ() + 0.5) + " " + turn * 90 + " 5");
				context.waitTicks(turn == 0 ? 200 : 20);
				SetupClientGameTest.shot(context, "classic_cave_" + turn);
			}
			if (caves.share < 0.02 || caves.percentile(0.99) > 20) {
				throw new AssertionError("caves are not like they should be");
			}
		}
	}

	private static Caves measure(ServerLevel level) {
		IntStream.Builder heights = IntStream.builder();
		long hollow = 0;
		long all = 0;
		BlockPos inside = BlockPos.ZERO;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int cx = 0; cx < CHUNKS; cx++) {
			for (int cz = 0; cz < CHUNKS; cz++) {
				LevelChunk chunk = level.getChunk(cx, cz);
				for (int column = 0; column < 16; column++) {
					int x = chunk.getPos().getBlockX(column % 4 * 4);
					int z = chunk.getPos().getBlockZ(column / 4 * 4);
					int run = 0;
					for (int y = BOTTOM; y <= TOP; y++) {
						BlockState state = chunk.getBlockState(pos.set(x, y, z));
						boolean open = state.isAir() || !state.getFluidState().isEmpty();
						all++;
						if (open) {
							hollow++;
							run++;
						} else if (run > 0) {
							heights.add(run);
							if (run == 5 && y < 20 && chunk.getBlockState(pos.set(x, y - 4, z)).isAir()) {
								inside = new BlockPos(x, y - 5, z);
							}
							run = 0;
						}
					}
				}
			}
		}
		int[] sorted = heights.build().toArray();
		Arrays.sort(sorted);
		return new Caves((double) hollow / all, sorted, inside);
	}
}

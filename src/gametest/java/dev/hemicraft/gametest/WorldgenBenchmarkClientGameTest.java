package dev.hemicraft.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/** How long new land takes. Run by hand, once as it is and once with the worldgen part of the config turned off. */
public final class WorldgenBenchmarkClientGameTest implements FabricClientGameTest {
	private static final int SIDE = 20;

	@Override
	@SuppressWarnings("try")
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().setUseConsistentSettings(false)
				.adjustSettings(creator -> creator.setSeed("unified")).create()) {
			context.waitFor(client -> client.level != null && client.player != null);
			context.waitTicks(200);
			StringBuilder times = new StringBuilder();
			double total = 0;
			for (int area = 0; area < 4; area++) {
				int x0 = 200 + area * 100;
				double ms = game.getServer().computeOnServer(server -> {
					long start = System.nanoTime();
					for (int x = 0; x < SIDE; x++) {
						for (int z = 0; z < SIDE; z++) {
							server.overworld().getChunk(x0 + x, -x0 + z);
						}
					}
					return (System.nanoTime() - start) / 1e6 / (SIDE * SIDE);
				});
				times.append(Math.round(ms * 100) / 100.0).append(' ');
				total += area == 0 ? 0 : ms; // the first area warms the code up
			}
			System.out.println("WORLDGEN box " + times + "ms per chunk, mean " + Math.round(total / 3 * 100) / 100.0);
		}
	}
}

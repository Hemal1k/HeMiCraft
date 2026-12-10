package dev.hemicraft.gametest;

import dev.hemicraft.client.ClientConfig;
import dev.hemicraft.worldgen.HCFeatures;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;

/** The oil barrens (ADR-0043) exist in a normal world. */
public final class BarrensClientGameTest implements FabricClientGameTest {
	@Override
	@SuppressWarnings("try")
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(creator -> {
			creator.setSeed("unified");
			creator.setAllowCommands(true);
		}).create()) {
			context.waitFor(client -> client.level != null && client.player != null);
			ClientConfig.get().map.minimap = false;
			game.getServer().runCommand("time set noon");
			game.getServer().runCommand("gamemode spectator @a");
			game.getServer().runCommand("gamerule send_command_feedback false");
			BlockPos barrens = game.getServer().computeOnServer(server -> find(server.overworld()));
			System.out.println("barrens " + Math.round(Math.hypot(barrens.getX(), barrens.getZ())) + " blocks from the origin at " + barrens);
			for (int[] view : new int[][] {{0, 45, 60, 25}, {60, 12, 90, 20}, {-30, 4, 210, 15}}) {
				int x = barrens.getX() + view[0];
				int z = barrens.getZ();
				game.getServer().runCommand("tp @a " + x + " 200 " + z);
				context.waitTicks(300);
				int y = game.getServer().computeOnServer(server -> server.overworld().getHeight(Heightmap.Types.WORLD_SURFACE, x, z));
				game.getServer().runCommand("tp @a " + x + " " + (y + view[1]) + " " + z + " " + view[2] + " " + view[3]);
				context.waitTicks(200);
				SetupClientGameTest.shot(context, "oil_barrens_" + view[1]);
			}
		}
	}

	private static BlockPos find(ServerLevel level) {
		var found = level.findClosestBiome3d(biome -> biome.is(HCFeatures.OIL_BARRENS), new BlockPos(0, 90, 0), 10000, 64, 64);
		if (found == null) {
			throw new AssertionError("no oil barrens within 10000 blocks");
		}
		return found.getFirst();
	}
}

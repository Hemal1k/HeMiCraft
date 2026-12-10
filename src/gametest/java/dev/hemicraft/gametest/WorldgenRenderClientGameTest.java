package dev.hemicraft.gametest;

import dev.hemicraft.worldgen.VolcanoKind;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import dev.hemicraft.worldgen.HCFeatures;

/**
 * Screenshots of world generation: a natural volcano (ADR-0036), rubber trees, and a marble cave (ADR-0034).
 */
public final class WorldgenRenderClientGameTest implements FabricClientGameTest {
	@Override
	@SuppressWarnings("try")
	public void runTest(ClientGameTestContext context) {
		volcano(context);
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			context.waitFor(client -> client.level != null && client.player != null);
			singleplayer.getServer().runCommand("time set noon");
			singleplayer.getServer().runCommand("gamemode spectator @a");
			BlockPos feet = singleplayer.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().getFirst().blockPosition());
			int x = feet.getX();
			int z = feet.getZ() + 40;
			for (int i = -2; i <= 2; i++) {
				singleplayer.getServer().runCommand("place feature hemicraft:rubber_tree " + (x + i * 8) + " " + feet.getY() + " " + (z - 22 + 3 * (i & 1)));
			}
			singleplayer.getServer().runCommand("tp @a " + (x + 0.5) + " " + (feet.getY() + 3) + " " + (z - 37.5) + " 0 -5");
			context.waitTicks(40);
			SetupClientGameTest.shot(context, "rubber_trees");

			int caveY = 20;
			// the cave goes where the player is, after the chunks there have loaded
			singleplayer.getServer().runCommand("tp @a " + (x + 200.5) + " " + caveY + " " + (z - 3.5) + " 0 10");
			context.waitTicks(60);
			// the test world is superflat: give the cave a block of stone to grow in
			singleplayer.getServer().runCommand("fill " + (x + 188) + " " + (caveY - 7) + " " + (z - 12) + " " + (x + 212) + " " + (caveY + 14) + " "
				+ (z + 12) + " stone");
			singleplayer.getServer().runCommand("place feature hemicraft:marble_cave " + (x + 200) + " " + caveY + " " + z);
			singleplayer.getServer().runCommand("effect give @a night_vision 60 0 true");
			context.waitTicks(40);
			SetupClientGameTest.shot(context, "marble_cave");
		}
	}

	/** The nearest natural volcano of every kind in a normal world. */
	@SuppressWarnings("try")
	private static void volcano(ClientGameTestContext context) {
		int distance = context.computeOnClient(client -> client.options.renderDistance().get());
		context.runOnClient(client -> client.options.renderDistance().set(16));
		try (TestSingleplayerContext singleplayer = context.worldBuilder().setUseConsistentSettings(false)
				.adjustSettings(creator -> {
					creator.setSeed("unified");
					creator.setAllowCommands(true);
				}).create()) {
			context.waitFor(client -> client.level != null && client.player != null);
			singleplayer.getServer().runCommand("time set noon");
			singleplayer.getServer().runCommand("weather clear");
			singleplayer.getServer().runCommand("gamemode spectator @a");
			for (VolcanoKind kind : VolcanoKind.values()) {
				BlockPos at = singleplayer.getServer().computeOnServer(server -> {
					ServerLevel level = server.overworld();
					var volcano = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(HCFeatures.volcano(kind));
					var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(volcano), BlockPos.ZERO, 30, false);
					if (found == null) {
						throw new AssertionError("no " + kind + " within 30 regions");
					}
					BlockPos pos = found.getFirst();
					level.getChunk(pos);
					return pos.offset(8, 0, 8).atY(level.getHeight(Heightmap.Types.WORLD_SURFACE, pos.getX() + 8, pos.getZ() + 8));
				});
				System.out.println(kind + " at " + at + ", " + (int) Math.sqrt(at.distSqr(BlockPos.ZERO)) + " blocks from the origin");
				singleplayer.getServer().runCommand("tp @a " + (at.getX() + 0.5) + " " + (at.getY() + 25) + " " + (at.getZ() - 165.5) + " 0 22");
				context.waitTicks(900);
				SetupClientGameTest.shot(context, kind.getSerializedName());
				singleplayer.getServer().runCommand("tp @a " + (at.getX() + 0.5) + " " + (at.getY() + 60) + " " + (at.getZ() - 40.5) + " 0 60");
				context.waitTicks(60);
				SetupClientGameTest.shot(context, kind.getSerializedName() + "_crater");
			}
		} finally {
			context.runOnClient(client -> client.options.renderDistance().set(distance));
		}
	}
}

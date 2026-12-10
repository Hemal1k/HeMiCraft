package dev.hemicraft.gametest;

import dev.hemicraft.client.ClientConfig;
import dev.hemicraft.worldgen.OilWellFeature;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;

/** Pictures for a look at new world features: an oil deposit, rubber trees in three biomes, the minimap. Not run by default. */
public final class CheckClientGameTest implements FabricClientGameTest {
	@Override
	@SuppressWarnings("try")
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext singleplayer = context.worldBuilder().setUseConsistentSettings(false)
				.adjustSettings(creator -> {
					creator.setSeed("unified");
					creator.setAllowCommands(true);
				}).create()) {
			context.waitFor(client -> client.level != null && client.player != null);
			var server = singleplayer.getServer();
			server.runCommand("time set noon");
			server.runCommand("weather clear");
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamemode spectator @a");
			BlockPos feet = context.computeOnClient(client -> client.player.blockPosition());

			// an oil deposit, 30 blocks east
			BlockPos pit = server.computeOnServer(s -> {
				ServerLevel level = s.overworld();
				// the flattest dry place within 80 blocks
				int x = feet.getX(), z = feet.getZ(), best = Integer.MAX_VALUE;
				for (int cx = -80; cx <= 80; cx += 8) {
					for (int cz = -80; cz <= 80; cz += 8) {
						int px = feet.getX() + cx, pz = feet.getZ() + cz;
						level.getChunk(px >> 4, pz >> 4);
						int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
						for (int dx = -6; dx <= 6; dx += 2) {
							for (int dz = -6; dz <= 6; dz += 2) {
								int h = level.getHeight(Heightmap.Types.OCEAN_FLOOR, px + dx, pz + dz);
								low = Math.min(low, h);
								high = Math.max(high, h);
							}
						}
						boolean dry = level.getHeight(Heightmap.Types.WORLD_SURFACE, px, pz) == level.getHeight(Heightmap.Types.OCEAN_FLOOR, px, pz)
							&& low > level.getSeaLevel();
						if (dry && high - low < best) {
							best = high - low;
							x = px;
							z = pz;
						}
					}
				}
				int surface = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
				OilWellFeature.generate(level, RandomSource.create(3), new BlockPos(x, surface - 16, z), 6, surface);
				return new BlockPos(x, surface, z);
			});
			server.runCommand("tp @a " + (pit.getX() + 0.5) + " " + (pit.getY() + 7) + " " + (pit.getZ() + 9.5) + " 180 40");
			context.waitTicks(60);
			SetupClientGameTest.shot(context, "check_oil_pit");
			server.runCommand("tp @a " + (pit.getX() - 9.5) + " " + (pit.getY() + 4) + " " + (pit.getZ() + 0.5) + " -90 15");
			context.waitTicks(20);
			SetupClientGameTest.shot(context, "check_oil_pit_side");
			server.runCommand("effect give @a night_vision 600 0 true");
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("tp @a " + (pit.getX() + 0.5) + " " + (pit.getY() - 16 + 1.6) + " " + (pit.getZ() + 0.5) + " 0 25");
			context.waitTicks(20);
			SetupClientGameTest.shot(context, "check_oil_inside");

			for (ResourceKey<Biome> biome : System.getenv("HC_CHECK_ALL") == null ? java.util.List.<ResourceKey<Biome>>of() : java.util.List.of(Biomes.SWAMP, Biomes.JUNGLE, Biomes.FOREST, Biomes.BIRCH_FOREST)) {
				BlockPos at = server.computeOnServer(s -> {
					ServerLevel level = s.overworld();
					var found = level.findClosestBiome3d(holder -> holder.is(biome), feet, 6400, 32, 64);
					if (found == null) {
						return null;
					}
					BlockPos pos = found.getFirst();
					level.getChunk(pos);
					return pos.atY(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()));
				});
				if (at == null) {
					System.out.println("no " + biome.identifier());
					continue;
				}
				server.runCommand("tp @a " + (at.getX() + 0.5) + " " + (at.getY() + 6) + " " + (at.getZ() + 14.5) + " 180 10");
				context.waitTicks(80);
				server.runCommand("place feature hemicraft:rubber_tree " + at.getX() + " " + at.getY() + " " + at.getZ());
				server.runCommand("place feature hemicraft:rubber_tree " + (at.getX() + 5) + " " + at.getY() + " " + (at.getZ() - 3));
				context.waitTicks(20);
				SetupClientGameTest.shot(context, "check_rubber_" + biome.identifier().getPath());
			}

			SetupClientGameTest.hud(context, true);
			ClientConfig.get().map.minimap = true;
			server.runCommand("tp @a " + (feet.getX() + 0.5) + " " + (feet.getY() + 20) + " " + (feet.getZ() + 0.5) + " 0 30");
			context.waitTicks(400);
			SetupClientGameTest.shot(context, "check_minimap");
			ClientConfig.get().map.minimap = false;
			SetupClientGameTest.hud(context, false);
		}
	}
}

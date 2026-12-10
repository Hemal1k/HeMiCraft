package dev.hemicraft.gametest;

import dev.hemicraft.client.map.MapText;
import com.mojang.blaze3d.platform.InputConstants;
import dev.hemicraft.client.ClientConfig;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;

/** Minimap, cave map, world map and waypoints (ADR-0041) in a normal world; the map must be saved with the world. */
public final class MapClientGameTest implements FabricClientGameTest {
	@Override
	@SuppressWarnings("try")
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext singleplayer = context.worldBuilder().setUseConsistentSettings(false)
				.adjustSettings(creator -> {
					creator.setSeed("unified");
					creator.setAllowCommands(true);
				}).create()) {
			SetupClientGameTest.hud(context, true);
			ClientConfig.get().map.minimap = true;
			context.waitFor(client -> client.level != null && client.player != null);
			singleplayer.getServer().runCommand("time set noon");
			singleplayer.getServer().runCommand("gamerule send_command_feedback false");
			singleplayer.getServer().runCommand("gamemode creative @a");
			BlockPos feet = context.computeOnClient(client -> client.player.blockPosition());
			int top = singleplayer.getServer().computeOnServer(server -> server.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, feet.getX() + 12, feet.getZ()));
			singleplayer.getServer().runCommand("setblock " + (feet.getX() + 12) + " " + top + " " + feet.getZ()
				+ " hemicraft:quarry{stage:2,area:[I;" + (feet.getX() + 14) + "," + (feet.getZ() - 8) + "," + (feet.getX() + 30) + ","
				+ (feet.getZ() + 8) + "," + (top + 5) + "]}");
			singleplayer.getServer().runCommand("setblock " + (feet.getX() + 4) + " " + top + " " + (feet.getZ() + 12) + " hemicraft:nuclear_reactor");
			context.waitTicks(400);
			context.getInput().pressKey(InputConstants.KEY_N);
			context.waitTicks(5);
			SetupClientGameTest.shot(context, "map_waypoint");
			context.getInput().pressKey(InputConstants.KEY_RETURN);
			context.clickScreenButton("gui.done");
			context.waitTicks(5);
			singleplayer.getServer().runCommand("tp @a " + (feet.getX() + 30) + " " + (feet.getY() + 12) + " " + feet.getZ() + " 90 15");
			context.waitTicks(40);
			SetupClientGameTest.shot(context, "map_minimap");
			for (int i = 0; i < 4; i++) {
				singleplayer.getServer().runCommand("summon " + (i % 2 == 0 ? "cow" : "zombie") + " " + (feet.getX() + 24 + i * 3) + " " + top + " " + (feet.getZ() + 4)
					+ " {NoAI:1b,PersistenceRequired:1b}");
			}
			ClientConfig.get().map.avatars = true;
			context.waitTicks(10);
			SetupClientGameTest.shot(context, "map_avatars");
			ClientConfig.get().map.avatars = false;
			context.getInput().pressKey(InputConstants.KEY_M);
			context.waitTicks(5);
			SetupClientGameTest.shot(context, "map_world");
			ClientConfig.get().map.slimeChunks = true;
			context.waitTicks(2);
			SetupClientGameTest.shot(context, "map_slime");
			ClientConfig.get().map.slimeChunks = false;
			context.clickScreenButton(MapText.LIST);
			context.waitTicks(2);
			SetupClientGameTest.shot(context, "map_list");
			context.clickScreenButton("gui.done");
			context.waitTicks(2);
			context.clickScreenButton(MapText.SETTINGS);
			context.waitTicks(2);
			SetupClientGameTest.shot(context, "map_settings");
			context.clickScreenButton(MapText.SETTINGS);
			double startX = context.computeOnClient(client -> client.player.getX());
			context.getInput().setCursorPos(context.computeOnClient(client -> client.getWindow().getScreenWidth() / 2.0 + 160),
				context.computeOnClient(client -> client.getWindow().getScreenHeight() / 2.0));
			context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
			context.waitTicks(2);
			SetupClientGameTest.shot(context, "map_menu");
			context.clickScreenButton(MapText.TELEPORT);
			context.waitTicks(20);
			double movedX = context.computeOnClient(client -> client.player.getX());
			if (movedX - startX < 5) {
				throw new AssertionError("teleport from the map did not move the player: " + startX + " -> " + movedX);
			}
			context.setScreen(() -> null);

			BlockPos cave = singleplayer.getServer().computeOnServer(server -> {
				var level = server.overworld();
				for (BlockPos pos : BlockPos.betweenClosed(feet.atY(-10).offset(-50, 0, -50), feet.atY(45).offset(50, 0, 50))) {
					if (level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir() && !level.getBlockState(pos.below()).isAir()
							&& pos.getY() < level.getHeight(Heightmap.Types.OCEAN_FLOOR, pos.getX(), pos.getZ()) - 10) {
						return pos.immutable();
					}
				}
				throw new AssertionError("no cave near the start");
			});
			singleplayer.getServer().runCommand("effect give @a night_vision 600 0 true");
			singleplayer.getServer().runCommand("tp @a " + (cave.getX() + 0.5) + " " + cave.getY() + " " + (cave.getZ() + 0.5));
			context.waitTicks(60);
			SetupClientGameTest.shot(context, "map_cave");
			context.waitTicks(620);
			Path folder = singleplayer.getServer().computeOnServer(server -> server.getWorldPath(LevelResource.ROOT).resolve("hemicraft_map"));
			try (Stream<Path> files = Files.walk(folder)) {
				long tiles = files.filter(file -> file.toString().endsWith(".png")).count();
				if (tiles < 2 || !Files.exists(folder.resolve("waypoints.json")) || !Files.exists(folder.resolve("machines.json"))) {
					throw new AssertionError("map not saved: " + tiles + " tiles");
				}
			} catch (java.io.IOException e) {
				throw new AssertionError(e);
			}
			for (String dimension : new String[] {"the_nether", "the_end"}) {
				singleplayer.getServer().runCommand("gamemode spectator @a");
				singleplayer.getServer().runCommand("execute in minecraft:" + dimension + " run tp @a 0 " + (dimension.equals("the_end") ? 80 : 60) + " 0");
				if (dimension.equals("the_nether")) {
					context.waitTicks(60);
					BlockPos open = singleplayer.getServer().computeOnServer(server -> {
						var nether = server.getLevel(net.minecraft.world.level.Level.NETHER);
						for (BlockPos pos : BlockPos.betweenClosed(-40, 35, -40, 40, 85, 40)) {
							if (BlockPos.betweenClosedStream(pos.offset(-2, 0, -2), pos.offset(2, 3, 2)).allMatch(at -> nether.getBlockState(at).isAir())) {
								return pos.immutable();
							}
						}
						throw new AssertionError("no open place in the Nether");
					});
					singleplayer.getServer().runCommand("execute in minecraft:the_nether run tp @a " + open.getX() + " " + open.getY() + " " + open.getZ());
				}
				context.waitTicks(300);
				SetupClientGameTest.shot(context, "map_" + dimension);
				context.getInput().pressKey(InputConstants.KEY_M);
				context.waitTicks(5);
				SetupClientGameTest.shot(context, "map_world_" + dimension);
				context.setScreen(() -> null);
			}
			ClientConfig.get().map.minimap = false;
			SetupClientGameTest.hud(context, System.getenv(SetupClientGameTest.PACK_VARIABLE) == null);
		}
	}
}

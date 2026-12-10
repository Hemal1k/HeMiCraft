package dev.hemicraft.gametest;

import dev.hemicraft.HeMiCraft;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.Vec3i;

/** One picture of every ruin template from outside and one from above. Not in fabric.mod.json: run it by hand. */
public final class RuinAuditClientGameTest implements FabricClientGameTest {
	private static final String[] TEMPLATES = {
		"ruins/abandoned_factory_0", "ruins/derelict_oil_rig_0", "ruins/ruined_wind_station_0", "ruins/sealed_bunker_0", "ruins/lost_town_0",
		"ruins/lab/room/cells_0", "ruins/lab/room/core_0", "ruins/lab/room/generators_0", "ruins/lab/room/quarters_0", "ruins/lab/passage/corridor_0",
		"ruins/town/lot/flats_0", "ruins/town/lot/house_0", "ruins/town/lot/substation_0", "ruins/town/lot/water_tower_0", "ruins/town/lot/workshop_0",
		"ruins/town/lot/yard_0", "ruins/town/street/crossing_0", "ruins/town/works/depot_0", "ruins/town/works/factory_0",
		"ruins/town/works/power_plant_0", "ruins/town/works/steelworks_0", "village/plains_workshop"};

	@Override
	@SuppressWarnings("try")
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			context.waitFor(client -> client.level != null && client.player != null);
			game.getServer().runCommand("time set noon");
			game.getServer().runCommand("gamerule advance_time false");
			game.getServer().runCommand("gamemode spectator @a");
			context.waitTicks(100);
			game.getServer().runCommand("gamerule send_command_feedback false");
			dev.hemicraft.client.ClientConfig.get().map.minimap = false;
			int ground = context.computeOnClient(client -> client.player.blockPosition().getY()) - 1;
			String only = System.getenv("HC_AUDIT");
			for (int i = 0; i < TEMPLATES.length; i++) {
				String name = TEMPLATES[i];
				if (only != null && java.util.Arrays.stream(only.split(",")).noneMatch(name::contains)) {
					continue;
				}
				Vec3i size = game.getServer().computeOnServer(server -> server.getStructureTemplateManager().get(HeMiCraft.id(name)).orElseThrow().getSize());
				int x = i * 120;
				int y = name.contains("/lab/") ? ground + 1 : ground;
				int far = Math.max(size.getX(), Math.max(size.getY(), size.getZ()));
				game.getServer().runCommand("tp @a " + (x + size.getX() / 2.0 + far * 0.6) + " " + (y + size.getY() * 0.5 + far * 0.4) + " " + (size.getZ() / 2.0 - far * 0.6)
					+ " 45 24");
				context.waitTicks(60);
				game.getServer().runCommand("place template hemicraft:" + name + " " + x + " " + y + " 0");
				context.waitTicks(30);
				SetupClientGameTest.shot(context, "audit_" + name.replace('/', '_'));
				if (name.contains("/lab/")) {
					// rooms are closed boxes: look in from the door, then lift the roof for the other shots
					game.getServer().runCommand("tp @a " + (x + size.getX() / 2.0 + 0.5) + " " + (y + 2.2) + " 1.2 0 12");
					context.waitTicks(20);
					SetupClientGameTest.shot(context, "audit_in_" + name.replace('/', '_'));
					game.getServer().runCommand("fill " + x + " " + (y + size.getY() - 1) + " 0 " + (x + size.getX() - 1) + " " + (y + size.getY() - 1) + " "
						+ (size.getZ() - 1) + " air");
				}
				if (name.contains("bunker")) {
					// the bunker is underground: lift the earth and the roof of the rooms
					game.getServer().runCommand("fill " + x + " " + (y + 8) + " 0 " + (x + size.getX() - 1) + " " + (y + size.getY() - 1) + " "
						+ (size.getZ() - 1) + " air");
				}
				double above = name.contains("bunker") ? y + 26 : y + size.getY() + far * 0.9;
				game.getServer().runCommand("tp @a " + (x + size.getX() / 2.0) + " " + above + " " + (size.getZ() / 2.0) + " 0 90");
				context.waitTicks(20);
				SetupClientGameTest.shot(context, "audit_top_" + name.replace('/', '_'));
				// and one from the other side, closer
				game.getServer().runCommand("tp @a " + (x + size.getX() / 2.0 - far * 0.45) + " " + (y + size.getY() * 0.4 + 2) + " " + (size.getZ() / 2.0 + far * 0.55)
					+ " -140 14");
				context.waitTicks(20);
				SetupClientGameTest.shot(context, "audit_back_" + name.replace('/', '_'));
			}
		}
	}
}

package dev.hemicraft.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/** Every variant of every town building side by side. Not in fabric.mod.json: run it by hand after changing the plans. */
public final class RuinGalleryClientGameTest implements FabricClientGameTest {
	private static final String[] SMALL = {"house", "flats", "workshop", "water_tower", "substation", "yard"};
	private static final String[] LARGE = {"factory", "power_plant", "steelworks", "depot"};

	@Override
	@SuppressWarnings("try")
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			context.waitFor(client -> client.level != null && client.player != null);
			game.getServer().runCommand("time set noon");
			game.getServer().runCommand("gamemode spectator @a");
			game.getServer().runCommand("gamerule send_command_feedback false");
			int ground = context.computeOnClient(client -> client.player.blockPosition().getY()) - 1;
			dev.hemicraft.client.ClientConfig.get().map.minimap = false;
			int row = 0;
			for (String name : SMALL) {
				row(context, game, "town/lot/" + name, 17, 300 * row++, ground, name.equals("flats") ? 26 : 16);
			}
			for (String name : LARGE) {
				row(context, game, "town/works/" + name, 42, 300 * row++, ground, 40);
			}
		}
	}

	private static void row(ClientGameTestContext context, TestSingleplayerContext game, String name, int step, int z, int ground, int away) {
		int variants = step > 20 ? 3 : 5;
		int middle = step * variants / 2 - 3;
		game.getServer().runCommand("tp @a " + middle + " " + (ground + away * 2 / 3 + 4) + " " + (z - away) + " 0 28");
		context.waitTicks(40);
		for (int i = 0; i < variants; i++) {
			game.getServer().runCommand("place template hemicraft:ruins/" + name + "_" + i + " " + i * step + " " + ground + " " + z);
		}
		context.waitTicks(40);
		SetupClientGameTest.shot(context, "gallery_" + name.replace('/', '_'));
	}
}

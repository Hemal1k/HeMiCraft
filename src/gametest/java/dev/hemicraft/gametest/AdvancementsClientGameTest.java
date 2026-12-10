package dev.hemicraft.gametest;

import dev.hemicraft.HeMiCraft;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;

/** The advancement tab of the mod: opened by the manual, the rest earned step by step. */
public final class AdvancementsClientGameTest implements FabricClientGameTest {
	@Override
	@SuppressWarnings("try")
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			context.waitFor(client -> client.level != null && client.player != null);
			context.waitTicks(40);
			game.getServer().runOnServer(server -> {
				var player = server.getPlayerList().getPlayers().getFirst();
				var root = server.getAdvancements().get(HeMiCraft.id("main/root"));
				if (root == null || !player.getAdvancements().getOrStartProgress(root).isDone()) {
					throw new AssertionError("the manual did not open the advancement tab");
				}
			});
			game.getServer().runCommand("advancement grant @a from hemicraft:main/circuit");
			game.getServer().runCommand("advancement grant @a until hemicraft:main/quantum");
			context.waitTicks(40);
			context.setScreen(() -> {
				var advancements = net.minecraft.client.Minecraft.getInstance().player.connection.getAdvancements();
				AdvancementsScreen screen = new AdvancementsScreen(advancements);
				advancements.setSelectedTab(advancements.get(HeMiCraft.id("main/root")), true);
				return screen;
			});
			context.waitTicks(200);
			SetupClientGameTest.shot(context, "advancements");
			context.setScreen(() -> null);
		}
	}
}

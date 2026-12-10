package dev.hemicraft.gametest;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;
import dev.hemicraft.client.screen.BackpackScreen;
import dev.hemicraft.client.screen.MachineScreen;
import dev.hemicraft.client.settings.SettingsScreen;
import dev.hemicraft.client.ClientConfig;
import dev.hemicraft.machine.MachineBlockEntity;
import dev.hemicraft.machine.MachineMenu;
import dev.hemicraft.processing.ProcessingContent;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;

/** A guest on a dedicated server with a second player: map, settings, backpack, and a machine both have open. */
public final class ServerClientGameTest implements FabricClientGameTest {
	@Override
	@SuppressWarnings("try")
	public void runTest(ClientGameTestContext context) {
		try (TestDedicatedServerContext server = context.worldBuilder().createServer(); var connection = server.connect()) {
			context.waitFor(client -> client.level != null && client.player != null);
			SetupClientGameTest.hud(context, true);
			ClientConfig.get().map.minimap = true;
			String guest = context.computeOnClient(client -> client.player.getGameProfile().name());
			BlockPos machine = server.computeOnServer(running -> {
				ServerPlayer player = running.getPlayerList().getPlayerByName(guest);
				ServerLevel level = player.level();
				BlockPos pos = player.blockPosition().offset(2, 0, 2);
				level.setBlockAndUpdate(pos, ProcessingContent.macerator().block().defaultBlockState());
				ServerPlayer second = join(running, level);
				second.teleportTo(pos.getX() - 4, pos.getY(), pos.getZ() + 6);
				second.openMenu((MachineBlockEntity) level.getBlockEntity(pos));
				player.openMenu((MachineBlockEntity) level.getBlockEntity(pos));
				return pos;
			});
			server.runCommand("give " + guest + " hemicraft:field_backpack");
			context.waitForScreen(MachineScreen.class);
			server.runOnServer(running -> {
				ServerPlayer second = running.getPlayerList().getPlayerByName("second");
				((MachineMenu) second.containerMenu).clickMenuButton(second, MachineBlockEntity.BUTTON_SIDES);
			});
			context.waitTicks(10);
			int sides = context.computeOnClient(client -> ((MachineScreen) client.gui.screen()).getMenu().sides());
			if (sides != 1) {
				throw new AssertionError("the guest should see what the second player set: " + sides);
			}
			context.runOnClient(client -> client.player.closeContainer());
			context.waitTicks(100);
			SetupClientGameTest.shot(context, "server_minimap");
			context.getInput().pressKey(InputConstants.KEY_B);
			context.waitForScreen(BackpackScreen.class);
			context.runOnClient(client -> client.player.closeContainer());
			context.getInput().pressKey(InputConstants.KEY_M);
			context.waitTicks(10);
			SetupClientGameTest.shot(context, "server_map");
			context.setScreen(() -> new SettingsScreen(null));
			context.waitTicks(10);
			SetupClientGameTest.shot(context, "server_settings");
			context.setScreen(() -> null);
			server.runCommand("setblock " + machine.getX() + " " + machine.getY() + " " + machine.getZ() + " air");
		}
	}

	private static ServerPlayer join(MinecraftServer server, ServerLevel level) {
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "second"), false);
		ServerPlayer player = new ServerPlayer(server, level, cookie.gameProfile(), cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		server.getPlayerList().placeNewPlayer(connection, player, cookie);
		return player;
	}
}

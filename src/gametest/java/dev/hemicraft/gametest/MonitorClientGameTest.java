package dev.hemicraft.gametest;

import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.client.screen.EnergyMonitorScreen;
import dev.hemicraft.client.sound.MachineSounds;
import dev.hemicraft.energy.EnergyContent;
import dev.hemicraft.energy.cable.CableType;
import dev.hemicraft.energy.generator.CreativeGeneratorBlockEntity;
import dev.hemicraft.energy.storage.StorageTier;
import dev.hemicraft.machine.DirectionalMachineBlock;
import dev.hemicraft.machine.MachineBlockEntity;
import dev.hemicraft.processing.ProcessingContent;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** The energy monitor of a small factory, which can also be heard; screenshots {@code energy_monitor} and {@code energy_monitor_block}. */
public final class MonitorClientGameTest implements FabricClientGameTest {
	@Override
	@SuppressWarnings("try")
	public void runTest(ClientGameTestContext context) {
		context.runOnClient(client -> {
			client.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.02);
			client.options.getSoundSourceOptionInstance(SoundSource.BLOCKS).set(1.0);
		});
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			context.waitFor(client -> client.level != null && client.player != null);
			BlockPos monitor = singleplayer.getServer().computeOnServer(server -> {
				ServerLevel level = server.overworld();
				BlockPos pos = server.getPlayerList().getPlayers().getFirst().blockPosition().offset(0, 1, 3);
				Block cable = EnergyContent.CABLES.get(CableType.INSULATED_COPPER);
				level.setBlockAndUpdate(pos, EnergyContent.ENERGY_MONITOR.defaultBlockState());
				level.setBlockAndUpdate(pos.east(), EnergyContent.STORAGE.get(StorageTier.BATBOX).block().defaultBlockState()
					.setValue(DirectionalMachineBlock.FACING, Direction.SOUTH));
				generator(level, pos.east(2));
				for (int x = 1; x >= -2; x--) {
					level.setBlockAndUpdate(pos.offset(x, 0, 1), cable.defaultBlockState());
				}
				for (int x = -1; x >= -2; x--) {
					level.setBlockAndUpdate(pos.offset(x, 0, 0), ProcessingContent.macerator().block().defaultBlockState());
					((MachineBlockEntity) level.getBlockEntity(pos.offset(x, 0, 0))).setItem(0, new ItemStack(Items.COBBLESTONE, x == -1 ? 64 : 2));
				}
				return pos;
			});
			singleplayer.getServer().runCommand("tp @a " + (monitor.getX() + 0.5) + " " + (monitor.getY() - 1) + " " + (monitor.getZ() - 2) + " 0 2");
			context.waitTicks(400);
			List<MachineSounds.Kind> sounds = context.computeOnClient(client -> MachineSounds.playing());
			if (!sounds.equals(List.of(MachineSounds.Kind.GRIND))) {
				throw new AssertionError("two working macerators should make one sound: " + sounds);
			}
			SetupClientGameTest.shot(context, "energy_monitor_block");
			singleplayer.getServer().runOnServer(server -> server.overworld().setBlockAndUpdate(monitor.east(2), Blocks.AIR.defaultBlockState()));
			context.waitTicks(600);
			singleplayer.getServer().runOnServer(server -> generator(server.overworld(), monitor.east(2)));
			context.getInput().pressKey(options -> options.keyUse);
			context.waitForScreen(EnergyMonitorScreen.class);
			context.waitTicks(900);
			int scale = context.computeOnClient(client -> client.getWindow().getGuiScale());
			int[] middle = context.computeOnClient(client -> new int[] {client.getWindow().getGuiScaledWidth() / 2, client.getWindow().getGuiScaledHeight() / 2});
			context.getInput().setCursorPos((middle[0] + 20) * scale, (middle[1] - 20) * scale);
			context.waitTicks(5);
			SetupClientGameTest.shot(context, "energy_monitor");
			context.setScreen(() -> null);
		}
	}

	private static void generator(ServerLevel level, BlockPos pos) {
		level.setBlockAndUpdate(pos, EnergyContent.CREATIVE_GENERATOR.block().defaultBlockState());
		((CreativeGeneratorBlockEntity) level.getBlockEntity(pos)).setTier(EnergyTier.LV);
	}
}

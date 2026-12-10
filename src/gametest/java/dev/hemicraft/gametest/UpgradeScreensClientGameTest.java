package dev.hemicraft.gametest;

import dev.hemicraft.logistics.LogisticsContent;
import dev.hemicraft.machine.MachineBlockEntity;
import dev.hemicraft.machine.UpgradeItem;
import dev.hemicraft.machine.Machines;
import dev.hemicraft.processing.ProcessingContent;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** The windows of the machines that took IC2 upgrades in 3.0 (ADR-0064); screenshots {@code upgrades_<machine>}. */
public final class UpgradeScreensClientGameTest implements FabricClientGameTest {
	@Override
	@SuppressWarnings("try")
	public void runTest(ClientGameTestContext context) {
		List<Machines.Entry<?>> machines = List.of(LogisticsContent.QUARRY, LogisticsContent.MINING_WELL, LogisticsContent.FILLER,
			LogisticsContent.FARMING_MACHINE, LogisticsContent.AUTO_CRAFTER, LogisticsContent.REFINERY);
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			context.waitFor(client -> client.level != null && client.player != null);
			context.waitTicks(5);
			for (int i = 0; i < machines.size(); i++) {
				Machines.Entry<?> entry = machines.get(i);
				int offset = i;
				singleplayer.getServer().runOnServer(server -> {
					ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
					ServerLevel level = player.level();
					BlockPos pos = player.blockPosition().offset(3 + offset, 0, 3);
					level.setBlockAndUpdate(pos, entry.block().defaultBlockState());
					MachineBlockEntity machine = (MachineBlockEntity) level.getBlockEntity(pos);
					int first = machine.layout().size() - 4;
					machine.setItem(first, new ItemStack(ProcessingContent.upgrade(UpgradeItem.Type.OVERCLOCKER), 2));
					machine.setItem(first + 3, new ItemStack(ProcessingContent.upgrade(UpgradeItem.Type.TRANSFORMER)));
					player.openMenu(machine);
				});
				context.waitTicks(10);
				SetupClientGameTest.shot(context, "upgrades_" + entry.block().asItem().toString().replace("hemicraft:", ""));
			}
		}
	}
}

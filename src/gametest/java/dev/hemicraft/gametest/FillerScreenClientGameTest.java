package dev.hemicraft.gametest;

import dev.hemicraft.logistics.LogisticsContent;
import dev.hemicraft.logistics.quarry.FillerBlockEntity;
import dev.hemicraft.logistics.quarry.FillerPattern;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Opens a filler with blocks and the pyramid pattern; screenshot {@code filler} checks the slots and pattern button. */
public final class FillerScreenClientGameTest implements FabricClientGameTest {
	@Override
	@SuppressWarnings("try")
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			context.waitFor(client -> client.level != null && client.player != null);
			context.waitTicks(5);
			singleplayer.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				ServerLevel level = player.level();
				BlockPos pos = player.blockPosition().offset(3, 0, 3);
				level.setBlockAndUpdate(pos, LogisticsContent.FILLER.block().defaultBlockState());
				FillerBlockEntity filler = (FillerBlockEntity) level.getBlockEntity(pos);
				filler.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
				filler.setItem(1, new ItemStack(Items.STONE_BRICKS, 32));
				filler.setItem(4, new ItemStack(Items.GLASS, 16));
				filler.setPattern(FillerPattern.PYRAMID);
				filler.energy().generate(5_000);
				player.openMenu(filler);
			});
			context.waitTicks(10);
			SetupClientGameTest.shot(context, "filler");
		}
	}
}

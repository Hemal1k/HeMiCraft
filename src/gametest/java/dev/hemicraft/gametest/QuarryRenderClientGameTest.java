package dev.hemicraft.gametest;

import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.energy.EnergyContent;
import dev.hemicraft.energy.generator.CreativeGeneratorBlockEntity;
import dev.hemicraft.logistics.LogisticsContent;
import dev.hemicraft.logistics.quarry.QuarryBlockEntity;
import dev.hemicraft.machine.HorizontalMachineBlock;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

/**
 * A powered quarry builds its frame and starts mining; the client must receive the drill position (the renderer draws
 * the gantry and drill head from it). Takes a screenshot from above (build/run/clientGameTest/screenshots).
 */
public final class QuarryRenderClientGameTest implements FabricClientGameTest {
	@Override
	@SuppressWarnings("try")
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			context.waitFor(client -> client.level != null && client.player != null);
			singleplayer.getServer().runCommand("time set noon");
			context.waitTicks(5);
			BlockPos quarry = singleplayer.getServer().computeOnServer(server -> {
				ServerLevel level = server.overworld();
				BlockPos pos = server.getPlayerList().getPlayers().getFirst().blockPosition().south(3);
				// facing the player: the default area lies behind the quarry, away from the player
				level.setBlockAndUpdate(pos, LogisticsContent.QUARRY.block().defaultBlockState().setValue(HorizontalMachineBlock.FACING, Direction.NORTH));
				level.setBlockAndUpdate(pos.west(), EnergyContent.CREATIVE_GENERATOR.block().defaultBlockState());
				((CreativeGeneratorBlockEntity) level.getBlockEntity(pos.west())).setTier(EnergyTier.MV);
				level.setBlockAndUpdate(pos.above(8).north(), Blocks.GLASS.defaultBlockState()); // a place to watch from
				return pos;
			});
			singleplayer.getServer().runCommand("tp @a " + (quarry.getX() + 0.5) + " " + (quarry.getY() + 9) + " " + (quarry.getZ() - 0.5) + " 0 55");
			context.waitFor(client -> client.level.getBlockEntity(quarry) instanceof QuarryBlockEntity entity && entity.cursor() != null, 1200);
			context.waitTicks(100); // let the drill go down a little
			SetupClientGameTest.shot(context, "quarry");
		}
	}
}

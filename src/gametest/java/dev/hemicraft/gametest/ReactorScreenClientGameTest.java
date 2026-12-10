package dev.hemicraft.gametest;

import dev.hemicraft.nuclear.NuclearContent;
import dev.hemicraft.nuclear.ReactorBlockEntity;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/** Opens a running reactor with one chamber; screenshot {@code reactor} checks the grid, locked columns and heat bar. */
public final class ReactorScreenClientGameTest implements FabricClientGameTest {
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
				level.setBlockAndUpdate(pos, NuclearContent.NUCLEAR_REACTOR.block().defaultBlockState());
				level.setBlockAndUpdate(pos.above(), NuclearContent.REACTOR_CHAMBER.defaultBlockState());
				level.setBlockAndUpdate(pos.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
				ReactorBlockEntity reactor = (ReactorBlockEntity) level.getBlockEntity(pos);
				reactor.setItem(0, new ItemStack(NuclearContent.QUAD_URANIUM_FUEL_ROD));
				reactor.setItem(1, new ItemStack(NuclearContent.HEAT_EXCHANGER));
				reactor.setItem(9, new ItemStack(NuclearContent.COOLANT_CELL_30K));
				reactor.setItem(10, new ItemStack(NuclearContent.OVERCLOCKED_HEAT_VENT));
				reactor.setItem(2, new ItemStack(NuclearContent.NEUTRON_REFLECTOR));
				reactor.setItem(3, new ItemStack(NuclearContent.REACTOR_PLATING));
				reactor.setHullHeat(4_000);
				reactor.reactorSecond(level);
				player.openMenu(reactor);
			});
			context.waitTicks(10);
			SetupClientGameTest.shot(context, "reactor");
		}
	}
}

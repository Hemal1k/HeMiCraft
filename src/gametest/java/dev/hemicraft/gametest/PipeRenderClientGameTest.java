package dev.hemicraft.gametest;

import dev.hemicraft.logistics.LogisticsContent;
import dev.hemicraft.logistics.fluid.TankBlockEntity;
import dev.hemicraft.logistics.pipe.FluidPipeBlockEntity;
import dev.hemicraft.logistics.pipe.PipeBlockEntity;
import dev.hemicraft.logistics.pipe.PipeType;
import dev.hemicraft.logistics.pipe.TravellingItem;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;

/**
 * Places a row of every pipe type in front of the player, sends items through it and takes a screenshot
 * (build/run/clientGameTest/screenshots): checks that pipe models and the travelling item renderer work on a client.
 */
public final class PipeRenderClientGameTest implements FabricClientGameTest {
	@Override
	@SuppressWarnings("try")
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			context.waitFor(client -> client.level != null && client.player != null);
			singleplayer.getServer().runCommand("tp @a ~ ~ ~ 0 25");
			singleplayer.getServer().runCommand("time set noon");
			context.waitTicks(5);
			singleplayer.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				ServerLevel level = player.level();
				BlockPos start = player.blockPosition().offset(-5, 1, 4);
				PipeType[] types = PipeType.values();
				for (int i = 0; i < types.length; i++) {
					PipeType type = types[i] == PipeType.VOID || types[i].extracts() ? PipeType.STONE : types[i];
					level.setBlockAndUpdate(start.east(i), LogisticsContent.ITEM_PIPES.get(type).defaultBlockState());
				}
				level.setBlockAndUpdate(start.east(types.length), Blocks.CHEST.defaultBlockState());
				// a second row with every type, unconnected (except where neighbours match), to see all textures
				for (int i = 0; i < types.length; i++) {
					level.setBlockAndUpdate(start.east(i).above(2), LogisticsContent.ITEM_PIPES.get(types[i]).defaultBlockState());
				}
				// fluids: a lava tank and water / lava inside fluid pipes, one row lower
				BlockPos fluids = start.below(1).south(1);
				level.setBlockAndUpdate(fluids, LogisticsContent.TANK.defaultBlockState());
				if (level.getBlockEntity(fluids) instanceof TankBlockEntity tank) {
					tank.tank.variant = FluidVariant.of(Fluids.LAVA);
					tank.tank.amount = 10 * FluidConstants.BUCKET;
				}
				level.setBlockAndUpdate(fluids.above(), LogisticsContent.TANK.defaultBlockState());
				if (level.getBlockEntity(fluids.above()) instanceof TankBlockEntity tank) {
					tank.tank.variant = FluidVariant.of(Fluids.WATER);
					tank.tank.amount = 4 * FluidConstants.BUCKET;
				}
				for (int i = 1; i <= 4; i++) {
					level.setBlockAndUpdate(fluids.east(i), LogisticsContent.FLUID_PIPES.get(PipeType.STONE).defaultBlockState());
					if (level.getBlockEntity(fluids.east(i)) instanceof FluidPipeBlockEntity pipe) {
						pipe.tank().variant = FluidVariant.of(i % 2 == 0 ? Fluids.LAVA : Fluids.WATER);
						pipe.tank().amount = pipe.tank().getCapacity() * i / 4;
					}
				}
				// oil and fuel: a fuel tank, an oil source in the world, and the two engines
				level.setBlockAndUpdate(fluids.east(6), LogisticsContent.TANK.defaultBlockState());
				if (level.getBlockEntity(fluids.east(6)) instanceof TankBlockEntity tank) {
					tank.tank.variant = FluidVariant.of(dev.hemicraft.logistics.oil.OilContent.FUEL.source());
					tank.tank.amount = 12 * FluidConstants.BUCKET;
				}
				level.setBlockAndUpdate(fluids.east(8), dev.hemicraft.logistics.oil.OilContent.OIL.block().defaultBlockState());
				level.setBlockAndUpdate(fluids.east(10), LogisticsContent.REDSTONE_ENGINE.block().defaultBlockState());
				level.setBlockAndUpdate(fluids.east(11), LogisticsContent.COMBUSTION_ENGINE.block().defaultBlockState()
					.setValue(dev.hemicraft.logistics.engine.EngineBlock.STAGE, 3));
				// quarry content: frame pieces, quarry, mining well over its pipe, landmark (row in front, on the ground)
				BlockPos quarry = start.north(2).below(1).east(1);
				level.setBlockAndUpdate(quarry, LogisticsContent.FRAME.defaultBlockState());
				level.setBlockAndUpdate(quarry.east(1), LogisticsContent.FRAME.defaultBlockState());
				level.setBlockAndUpdate(quarry.east(3), LogisticsContent.QUARRY.block().defaultBlockState());
				level.setBlockAndUpdate(quarry.east(5).above(1), LogisticsContent.MINING_WELL.block().defaultBlockState());
				level.setBlockAndUpdate(quarry.east(5), LogisticsContent.MINING_PIPE.defaultBlockState());
				level.setBlockAndUpdate(quarry.east(7).below(1), Blocks.STONE.defaultBlockState());
				level.setBlockAndUpdate(quarry.east(7), LogisticsContent.LANDMARK.defaultBlockState());
				for (int i = 0; i < 6; i++) {
					if (level.getBlockEntity(start.east(i * 2)) instanceof PipeBlockEntity pipe) {
						pipe.receive(level, new TravellingItem(new ItemStack(i % 2 == 0 ? Items.DIAMOND : Items.COBBLESTONE), Direction.WEST, null,
							0.3F, PipeType.EXTRACT_SPEED));
					}
				}
			});
			context.waitTicks(20);
			SetupClientGameTest.shot(context, "pipes");
			// facades and paint (ADR-0034) on the upper row: facades facing the camera, painted pipes in between
			BlockPos row = singleplayer.getServer().computeOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				ServerLevel level = player.level();
				BlockPos at = player.blockPosition().offset(-5, 6, 8);
				net.minecraft.world.level.block.Block[] facades = {Blocks.STONE_BRICKS, Blocks.OAK_PLANKS, Blocks.GLASS, Blocks.BRICKS,
					Blocks.QUARTZ_BLOCK, Blocks.GRASS_BLOCK};
				for (int i = 0; i < 11; i++) {
					level.setBlockAndUpdate(at.east(i), LogisticsContent.ITEM_PIPES.get(PipeType.STONE).defaultBlockState());
				}
				for (int i = 0; i < 11; i++) {
					if (level.getBlockEntity(at.east(i)) instanceof PipeBlockEntity pipe) {
						if (i % 2 == 0) {
							pipe.covers().setFacade(Direction.NORTH, facades[i / 2].defaultBlockState());
							if (i == 4) {
								pipe.covers().setFacade(Direction.UP, Blocks.IRON_BLOCK.defaultBlockState());
							}
						} else {
							pipe.covers().setColor(net.minecraft.world.item.DyeColor.byId(i * 3 % 16));
						}
					}
				}
				for (int i = 0; i < 11; i++) {
					dev.hemicraft.logistics.pipe.AbstractPipeBlock.refreshConnections(level, at.east(i));
				}
				return at;
			});
			singleplayer.getServer().runCommand("gamemode spectator @a");
			singleplayer.getServer().runCommand("tp @a " + (row.getX() + 5.5) + " " + (row.getY() - 1) + " " + (row.getZ() - 4.5) + " 0 0");
			context.waitTicks(20);
			SetupClientGameTest.shot(context, "covers");
		}
	}
}

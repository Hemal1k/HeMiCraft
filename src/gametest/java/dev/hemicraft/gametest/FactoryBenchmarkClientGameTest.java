package dev.hemicraft.gametest;

import dev.hemicraft.HeMiCraft;
import dev.hemicraft.energy.EnergyContent;
import dev.hemicraft.energy.cable.CableType;
import dev.hemicraft.logistics.LogisticsContent;
import dev.hemicraft.logistics.pipe.PipeType;
import dev.hemicraft.machine.MachineBlockEntity;
import dev.hemicraft.machine.recipe.MachineRecipeKind;
import dev.hemicraft.processing.ProcessingContent;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

/**
 * Performance benchmark (Phase 10): a big factory of {@value #ROWS} rows, each four LV creative generators feeding
 * {@value #LENGTH} tin cables with a working macerator on every cable, plus a powered wooden pipe moving a chest of
 * cobblestone through {@value #LENGTH} cobblestone pipes. Server tick time is measured before and after; the factory
 * must really work (machines progress, items arrive) and stay within the budget.
 */
public final class FactoryBenchmarkClientGameTest implements FabricClientGameTest {
	private static final int ROWS = 16;
	private static final int LENGTH = 32;
	/** Extra server time per tick the whole factory may cost, in milliseconds (a tick has 50). */
	private static final double BUDGET_MS = 10.0;
	private static final int WARM_UP = 900;

	@Override
	@SuppressWarnings("try")
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			TestServerContext server = singleplayer.getServer();
			context.waitFor(client -> client.level != null && client.player != null);
			context.waitTicks(200);
			double baseline = mspt(context, server);
			BlockPos origin = server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().blockPosition().offset(-LENGTH / 2, 30,
				-ROWS * 3 / 2));
			server.runOnServer(s -> build(s.overworld(), origin));
			context.waitTicks(WARM_UP); // nearest sinks fill their buffers first; measure the steady state
			double loaded = mspt(context, server);
			long[] result = server.computeOnServer(s -> check(s.overworld(), origin));
			double delta = loaded - baseline;
			HeMiCraft.LOGGER.info("Factory benchmark: {} machines, {} cables, {} pipes, {} generators; server tick {} ms -> {} ms (+{} ms); "
					+ "{} machines working, {} items moved by pipes", ROWS * LENGTH, ROWS * LENGTH, ROWS * LENGTH, ROWS * 4, fmt(baseline), fmt(loaded),
				fmt(delta), result[0], result[1]);
			if (result[0] < ROWS * LENGTH * 9 / 10) {
				throw new AssertionError("only " + result[0] + " of " + ROWS * LENGTH + " macerators are working");
			}
			if (result[1] < ROWS) {
				throw new AssertionError("pipes moved only " + result[1] + " items");
			}
			if (delta > BUDGET_MS) {
				throw new AssertionError("factory costs " + fmt(delta) + " ms per tick, budget " + BUDGET_MS);
			}
			SetupClientGameTest.shot(context, "factory_benchmark");
		}
	}

	/** Average server tick time over the last 100 ticks, in milliseconds. */
	private static double mspt(ClientGameTestContext context, TestServerContext server) {
		context.waitTicks(100);
		return server.computeOnServer(MinecraftServer::getAverageTickTimeNanos) / 1_000_000.0;
	}

	private static String fmt(double ms) {
		return String.format(java.util.Locale.ROOT, "%.2f", ms);
	}

	private static void build(ServerLevel level, BlockPos origin) {
		for (int row = 0; row < ROWS; row++) {
			BlockPos start = origin.offset(0, 0, row * 3);
			for (int x = 0; x < LENGTH; x++) {
				if (x % 8 == 4) {
					level.setBlockAndUpdate(start.east(x).below(), EnergyContent.CREATIVE_GENERATOR.block().defaultBlockState());
				}
				level.setBlockAndUpdate(start.east(x), EnergyContent.CABLES.get(CableType.TIN).defaultBlockState());
				BlockPos machine = start.east(x).above();
				level.setBlockAndUpdate(machine, ProcessingContent.RECIPE_MACHINES.get(MachineRecipeKind.MACERATING).block().defaultBlockState());
				((MachineBlockEntity) level.getBlockEntity(machine)).setItem(ProcessingContent.INPUT_SLOT, new ItemStack(Items.COBBLESTONE, 64));
			}
			BlockPos pipes = start.south();
			level.setBlockAndUpdate(pipes.west(), Blocks.CHEST.defaultBlockState());
			ChestBlockEntity source = (ChestBlockEntity) level.getBlockEntity(pipes.west());
			for (int slot = 0; slot < source.getContainerSize(); slot++) {
				source.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
			}
			level.setBlockAndUpdate(pipes, LogisticsContent.ITEM_PIPES.get(PipeType.WOODEN).defaultBlockState());
			for (int x = 1; x < LENGTH - 1; x++) {
				level.setBlockAndUpdate(pipes.east(x), LogisticsContent.ITEM_PIPES.get(PipeType.COBBLESTONE).defaultBlockState());
			}
			level.setBlockAndUpdate(pipes.east(LENGTH - 1), Blocks.CHEST.defaultBlockState());
		}
	}

	/** {working macerators, items the wooden pipes pulled out of the source chests}. */
	private static long[] check(ServerLevel level, BlockPos origin) {
		long working = 0;
		long moved = 0;
		for (int row = 0; row < ROWS; row++) {
			BlockPos start = origin.offset(0, 0, row * 3);
			for (int x = 0; x < LENGTH; x++) {
				MachineBlockEntity machine = (MachineBlockEntity) level.getBlockEntity(start.east(x).above());
				if (machine.getItem(ProcessingContent.INPUT_SLOT).getCount() < 64 || !machine.getItem(ProcessingContent.OUTPUT_SLOT).isEmpty()
					|| machine.energy().stored() > 0) {
					working++;
				}
			}
			ChestBlockEntity source = (ChestBlockEntity) level.getBlockEntity(start.south().west());
			moved += source.getContainerSize() * 64L - source.countItem(Items.COBBLESTONE);
		}
		return new long[] {working, moved};
	}
}

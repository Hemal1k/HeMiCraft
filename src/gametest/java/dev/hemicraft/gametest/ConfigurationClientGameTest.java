package dev.hemicraft.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.client.screen.FilterScreen;
import dev.hemicraft.client.screen.MachineScreen;
import dev.hemicraft.energy.EnergyContent;
import dev.hemicraft.energy.generator.CreativeGeneratorBlockEntity;
import dev.hemicraft.logistics.LogisticsContent;
import dev.hemicraft.logistics.pipe.PipeType;
import dev.hemicraft.processing.ProcessingContent;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/** The sides of a machine and the filter of a pipe, used with the mouse; screenshots {@code machine_sides} and {@code sorting_filter}. */
public final class ConfigurationClientGameTest implements FabricClientGameTest {
	@Override
	@SuppressWarnings("try")
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			context.waitFor(client -> client.level != null && client.player != null);
			BlockPos machine = singleplayer.getServer().computeOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				ServerLevel level = player.level();
				BlockPos pos = player.blockPosition().offset(0, 1, 3);
				level.setBlockAndUpdate(pos, ProcessingContent.macerator().block().defaultBlockState());
				level.setBlockAndUpdate(pos.south(), EnergyContent.CREATIVE_GENERATOR.block().defaultBlockState());
				((CreativeGeneratorBlockEntity) level.getBlockEntity(pos.south())).setTier(EnergyTier.MV);
				return pos;
			});
			singleplayer.getServer().runCommand("tp @a " + (machine.getX() + 0.5) + " " + (machine.getY() - 1) + " " + (machine.getZ() - 2) + " 0 2");
			context.waitTicks(30);
			context.getInput().pressKey(options -> options.keyUse);
			context.waitForScreen(MachineScreen.class);
			click(context, context.computeOnClient(client -> ((MachineScreen) client.gui.screen()).sidesArea()), 13, 12);
			// the top: unfolded in the middle of the upper row
			click(context, context.computeOnClient(client -> ((MachineScreen) client.gui.screen()).sidesArea()), 34, 33);
			context.waitTicks(10);
			SetupClientGameTest.shot(context, "machine_sides");
			int sides = singleplayer.getServer().computeOnServer(server -> ((dev.hemicraft.machine.MachineBlockEntity) server.overworld().getBlockEntity(machine)).sides());
			if (sides != 1 << 8) {
				throw new AssertionError("the top should only let items in: " + sides);
			}
			context.setScreen(() -> null);
			singleplayer.getServer().runOnServer(server -> {
				ServerLevel level = server.overworld();
				level.setBlockAndUpdate(machine.south(), Blocks.AIR.defaultBlockState());
				level.setBlockAndUpdate(machine, LogisticsContent.ITEM_PIPES.get(PipeType.DIAMOND).defaultBlockState());
				level.setBlockAndUpdate(machine.relative(Direction.EAST), Blocks.CHEST.defaultBlockState());
				level.setBlockAndUpdate(machine.below(), LogisticsContent.ITEM_PIPES.get(PipeType.STONE).defaultBlockState());
				server.getPlayerList().getPlayers().getFirst().getInventory().setItem(3, new ItemStack(Items.DIAMOND, 5));
			});
			singleplayer.getServer().runCommand("tp @a " + (machine.getX() + 0.5) + " " + (machine.getY() - 1) + " " + (machine.getZ() - 2) + " 0 2"); // the mouse turned the player
			context.waitTicks(20);
			context.getInput().pressKey(options -> options.keyUse);
			context.waitTicks(10);
			context.waitForScreen(FilterScreen.class);
			context.runOnClient(client -> {
				FilterScreen screen = (FilterScreen) client.gui.screen();
				screen.set(45, new ItemStack(Items.IRON_INGOT));
				screen.set(0, new ItemStack(Items.COBBLESTONE));
			});
			context.waitTicks(10);
			SetupClientGameTest.shot(context, "sorting_filter");
			context.setScreen(() -> null);
		}
	}

	private static void click(ClientGameTestContext context, Rect2i area, int x, int y) {
		int scale = context.computeOnClient(client -> client.getWindow().getGuiScale());
		context.getInput().setCursorPos((area.getX() + x) * scale, (area.getY() + y) * scale);
		context.waitTick();
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTick();
	}
}

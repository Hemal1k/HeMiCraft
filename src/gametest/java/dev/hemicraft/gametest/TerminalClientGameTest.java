package dev.hemicraft.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hemicraft.client.screen.TerminalScreen;
import dev.hemicraft.logistics.terminal.TerminalContent;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;

/** Searches and takes with the mouse; screenshots {@code terminal}, {@code terminal_screen} and {@code terminal_search}. */
public final class TerminalClientGameTest implements FabricClientGameTest {
	@Override
	@SuppressWarnings("try")
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			context.waitFor(client -> client.level != null && client.player != null);
			BlockPos terminal = singleplayer.getServer().computeOnServer(server -> {
				ServerLevel level = server.overworld();
				BlockPos pos = server.getPlayerList().getPlayers().getFirst().blockPosition().offset(0, 1, 6);
				List<Item> items = BuiltInRegistries.ITEM.stream().filter(item -> item != Items.AIR && item.getDefaultMaxStackSize() == 64
					&& BuiltInRegistries.ITEM.getKey(item).getNamespace().equals("hemicraft")).toList();
				int next = 0;
				for (int x = -2; x <= 2; x++) {
					for (int y = -1; y <= 1; y++) {
						if (x != 0 || y != 0) {
							level.setBlockAndUpdate(pos.offset(x, y, 0), Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.NORTH));
							for (int slot = 0; slot < 14; slot++) {
								((Container) level.getBlockEntity(pos.offset(x, y, 0))).setItem(slot, new ItemStack(items.get(next++ * 2 % items.size()), 64 - slot * 4));
							}
						}
					}
				}
				for (int slot = 14; slot < 27; slot++) {
					((Container) level.getBlockEntity(pos.above())).setItem(slot, new ItemStack(Items.REDSTONE, 64));
					((Container) level.getBlockEntity(pos.below())).setItem(slot, new ItemStack(slot < 18 ? Items.OAK_PLANKS : Items.COBBLESTONE, 64));
				}
				level.setBlockAndUpdate(pos, TerminalContent.TERMINAL.defaultBlockState());
				// an auto crafter laid out for sticks, touching a barrel: crafting on request (ADR-0069)
				BlockPos crafter = pos.offset(3, 0, 0);
				level.setBlockAndUpdate(crafter, dev.hemicraft.logistics.LogisticsContent.AUTO_CRAFTER.block().defaultBlockState());
				var auto = (dev.hemicraft.logistics.crafting.AutoCrafterBlockEntity) level.getBlockEntity(crafter);
				auto.setItem(0, new ItemStack(Items.OAK_PLANKS));
				auto.setItem(3, new ItemStack(Items.OAK_PLANKS));
				auto.energy().setStored(1_000);
				return pos;
			});
			singleplayer.getServer().runCommand("gamerule send_command_feedback false");
			singleplayer.getServer().runCommand("gamemode spectator @a");
			singleplayer.getServer().runCommand("tp @a " + (terminal.getX() + 2.5) + " " + (terminal.getY() - 0.6) + " " + (terminal.getZ() - 3.6) + " 25 8");
			context.waitTicks(80);
			SetupClientGameTest.shot(context, "terminal");
			singleplayer.getServer().runCommand("gamemode creative @a");
			singleplayer.getServer().runCommand("tp @a " + (terminal.getX() + 0.5) + " " + (terminal.getY() - 1) + " " + (terminal.getZ() - 2) + " 0 0");
			context.waitTicks(20);
			context.getInput().pressKey(options -> options.keyUse);
			context.waitForScreen(TerminalScreen.class);
			context.waitTicks(20);
			click(context, 8 + 9, 20 + 9, InputConstants.MOUSE_BUTTON_LEFT);
			context.runOnClient(client -> {
				if (!client.player.containerMenu.getCarried().is(Items.REDSTONE) || client.player.containerMenu.getCarried().getCount() != 64) {
					throw new AssertionError("not the first item: " + client.player.containerMenu.getCarried());
				}
			});
			click(context, 189 + 8, 133 + 8, InputConstants.MOUSE_BUTTON_LEFT);
			context.getInput().setCursorPos(5, 200);
			context.waitTicks(10);
			SetupClientGameTest.shot(context, "terminal_screen");
			click(context, 150, 10, InputConstants.MOUSE_BUTTON_LEFT);
			context.getInput().typeChars("plate");
			context.waitTicks(5);
			SetupClientGameTest.shot(context, "terminal_search");
			click(context, 150, 10, InputConstants.MOUSE_BUTTON_RIGHT);
			click(context, 150, 10, InputConstants.MOUSE_BUTTON_LEFT);
			context.getInput().typeChars("stick");
			context.waitTicks(20);
			context.getInput().setCursorPos(5, 200);
			context.waitTicks(3);
			SetupClientGameTest.shot(context, "terminal_craft");
			// sticky resin comes first, the stick that can be crafted second
			click(context, 8 + 18 + 9, 20 + 9, InputConstants.MOUSE_BUTTON_LEFT);
			context.waitTicks(60);
			long sticks = singleplayer.getServer().computeOnServer(server -> {
				long count = 0;
				for (int x = -2; x <= 2; x++) {
					for (int y = -1; y <= 1; y++) {
						if (server.overworld().getBlockEntity(terminal.offset(x, y, 0)) instanceof Container barrel) {
							count += barrel.countItem(Items.STICK);
						}
					}
				}
				return count;
			});
			if (sticks != 4) {
				throw new AssertionError("crafting on request should have made 4 sticks, made " + sticks);
			}
			context.setScreen(() -> null);
		}
	}

	private static void click(ClientGameTestContext context, int x, int y, int button) {
		int[] at = context.computeOnClient(client -> {
			int scale = client.getWindow().getGuiScale();
			return new int[] {((client.getWindow().getGuiScaledWidth() - 267) / 2 + x) * scale, ((client.getWindow().getGuiScaledHeight() - 224) / 2 + y) * scale};
		});
		context.getInput().setCursorPos(at[0], at[1]);
		context.waitTicks(3);
		context.getInput().pressMouse(button);
		context.waitTicks(5);
	}
}

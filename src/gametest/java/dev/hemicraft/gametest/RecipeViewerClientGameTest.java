package dev.hemicraft.gametest;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.Container;
import dev.hemicraft.client.screen.TerminalScreen;
import dev.hemicraft.logistics.terminal.TerminalContent;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.inventory.Slot;
import net.minecraft.client.renderer.Rect2i;
import dev.hemicraft.client.screen.FilterScreen;
import dev.hemicraft.client.screen.MachineScreen;
import dev.hemicraft.logistics.pipe.PipeType;
import dev.hemicraft.logistics.LogisticsContent;
import dev.hemicraft.redstone.bench.ProjectBenchMenu;
import dev.hemicraft.client.screen.ProjectBenchScreen;
import dev.hemicraft.redstone.RedstoneContent;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.mojang.blaze3d.platform.InputConstants;

/** Lays a recipe out with the plus button of the recipe viewer and drags an item into a filter; screenshots {@code viewer_*}. */
public final class RecipeViewerClientGameTest implements FabricClientGameTest {
	// in a window of 854 x 480 pixels
	private static final boolean REI = FabricLoader.getInstance().isModLoaded("roughlyenoughitems");
	private static final int PLUS_X = REI ? 295 : 283;
	private static final int PLUS_Y = REI ? 120 : 140;
	private static final int LIST_X = 340;
	private static final int LIST_Y = 94;

	@Override
	@SuppressWarnings("try")
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			context.waitFor(client -> client.level != null && client.player != null);
			BlockPos bench = singleplayer.getServer().computeOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				BlockPos pos = player.blockPosition().offset(0, 1, 2);
				server.overworld().setBlockAndUpdate(pos, RedstoneContent.PROJECT_BENCH.defaultBlockState());
				player.getInventory().setItem(1, new ItemStack(Items.IRON_INGOT, 20));
				player.getInventory().setItem(2, new ItemStack(Items.CHEST, 3));
				player.getInventory().setItem(3, new ItemStack(Items.HOPPER));
				return pos;
			});
			look(singleplayer, bench);
			context.waitTicks(100);
			context.getInput().pressKey(options -> options.keyUse);
			context.waitForScreen(ProjectBenchScreen.class);
			layOut(context, ProjectBenchMenu.HEIGHT);
			context.waitForScreen(ProjectBenchScreen.class);
			SetupClientGameTest.shot(context, "viewer_bench");
			check(context, "project bench");
			context.setScreen(() -> null);

			singleplayer.getServer().runOnServer(server -> server.overworld().setBlockAndUpdate(bench, LogisticsContent.AUTO_CRAFTER.block().defaultBlockState()));
			singleplayer.getServer().runCommand("give @a iron_ingot 20");
			look(singleplayer, bench);
			context.waitTicks(10);
			context.getInput().pressKey(options -> options.keyUse);
			context.waitForScreen(MachineScreen.class);
			layOut(context, 166);
			context.waitForScreen(MachineScreen.class);
			SetupClientGameTest.shot(context, "viewer_crafter");
			check(context, "auto crafter");
			context.setScreen(() -> null);

			singleplayer.getServer().runOnServer(server -> {
				server.overworld().setBlockAndUpdate(bench, TerminalContent.TERMINAL.defaultBlockState());
				server.overworld().setBlockAndUpdate(bench.above(), Blocks.BARREL.defaultBlockState());
				Container barrel = (Container) server.overworld().getBlockEntity(bench.above());
				barrel.setItem(0, new ItemStack(Items.HOPPER, 60));
				barrel.setItem(1, new ItemStack(Items.IRON_INGOT, 3));
				barrel.setItem(2, new ItemStack(Items.CHEST));
			});
			look(singleplayer, bench);
			context.waitTicks(10);
			context.getInput().pressKey(options -> options.keyUse);
			context.waitForScreen(TerminalScreen.class);
			context.waitTicks(20);
			int[] first = context.computeOnClient(client -> new int[] {(client.getWindow().getGuiScaledWidth() - 267) / 2 + 17, (client.getWindow().getGuiScaledHeight() - 224) / 2 + 29});
			layOut(context, first);
			context.waitForScreen(TerminalScreen.class);
			SetupClientGameTest.shot(context, "viewer_terminal");
			check(context, "storage terminal");
			context.setScreen(() -> null);

			singleplayer.getServer().runOnServer(server -> server.overworld().setBlockAndUpdate(bench, LogisticsContent.ITEM_PIPES.get(PipeType.DIAMOND).defaultBlockState()));
			look(singleplayer, bench);
			context.waitTicks(10);
			context.getInput().pressKey(options -> options.keyUse);
			context.waitForScreen(FilterScreen.class);
			context.waitTicks(10);
			Rect2i slot = context.computeOnClient(client -> ((FilterScreen) client.gui.screen()).area(4));
			cursor(context, LIST_X, LIST_Y);
			context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
			context.waitTicks(3);
			cursor(context, LIST_X - 20, LIST_Y);
			context.waitTicks(3);
			cursor(context, slot.getX() + 8, slot.getY() + 8);
			context.waitTicks(3);
			context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
			context.waitTicks(10);
			SetupClientGameTest.shot(context, "viewer_filter");
			ItemStack shown = singleplayer.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().getFirst().containerMenu.getSlot(4).getItem());
			if (shown.isEmpty()) {
				throw new AssertionError("the dragged item is not in the filter");
			}
			context.setScreen(() -> null);
		}
	}

	private static void look(TestSingleplayerContext singleplayer, BlockPos block) {
		singleplayer.getServer().runCommand("tp @a " + (block.getX() + 0.5) + " " + (block.getY() - 1) + " " + (block.getZ() - 1) + " 0 2");
	}

	/** Shows the recipe of the hopper in the inventory and clicks the plus next to it. */
	private static void layOut(ClientGameTestContext context, int height) {
		int[] hopper = context.computeOnClient(client -> {
			Slot slot = ((AbstractContainerScreen<?>) client.gui.screen()).getMenu().slots.stream().filter(s -> s.getItem().is(Items.HOPPER)).findFirst().orElseThrow();
			return new int[] {(client.getWindow().getGuiScaledWidth() - 176) / 2 + slot.x + 8, (client.getWindow().getGuiScaledHeight() - height) / 2 + slot.y + 8};
		});
		layOut(context, hopper);
	}

	private static void layOut(ClientGameTestContext context, int[] hopper) {
		cursor(context, hopper[0], hopper[1]);
		context.waitTicks(5);
		context.getInput().pressKey(InputConstants.KEY_R);
		context.waitTicks(20);
		SetupClientGameTest.shot(context, "viewer_recipe");
		cursor(context, PLUS_X, PLUS_Y);
		context.waitTicks(5);

		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(20);
	}

	private static void cursor(ClientGameTestContext context, int x, int y) {
		int scale = context.computeOnClient(client -> client.getWindow().getGuiScale());
		context.getInput().setCursorPos(x * scale, y * scale);
	}

	private static void check(ClientGameTestContext context, String what) {
		context.runOnClient(client -> {
			var slots = ((AbstractContainerScreen<?>) client.gui.screen()).getMenu().slots;
			if (!slots.get(4).getItem().is(Items.CHEST) || !slots.get(0).getItem().is(Items.IRON_INGOT)) {
				throw new AssertionError("no hopper recipe in the " + what);
			}
		});
	}
}

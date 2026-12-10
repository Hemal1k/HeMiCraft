package dev.hemicraft.gametest;

import dev.hemicraft.HeMiCraft;
import dev.hemicraft.client.compat.RecipeViewerHooks;
import dev.hemicraft.machine.recipe.MachineRecipeKind;
import dev.hemicraft.materials.Materials;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.item.ItemStack;

/** Machine recipes must reach the client (recipe viewers read them there); also opens a world with JEI loaded. */
public final class RecipeSyncClientGameTest implements FabricClientGameTest {
	@Override
	@SuppressWarnings("try") // the context only has to stay open while the checks run
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			context.waitFor(client -> client.level != null && client.player != null);
			context.waitTicks(40);
			for (MachineRecipeKind kind : MachineRecipeKind.values()) {
				int count = context.computeOnClient(client ->
					client.level.recipeAccess().getSynchronizedRecipes().getAllOfType(kind.type()).size());
				if (count == 0) {
					throw new AssertionError("no " + kind.id() + " recipes were synchronised to the client");
				}
			}
			int macerating = context.computeOnClient(client ->
				client.level.recipeAccess().getSynchronizedRecipes().getAllOfType(MachineRecipeKind.MACERATING.type()).size());
			if (macerating < 20) {
				throw new AssertionError("expected the full macerating list on the client, got " + macerating);
			}
			// ADR-0035: the extra JEI categories, facade crafting and information pages
			context.waitTicks(60);
			for (String category : new String[] {"canning", "combustion", "mass_fabrication", "refining"}) {
				boolean shown = context.computeOnClient(client -> RecipeViewerHooks.showCategory.test(HeMiCraft.id(category)));
				if (!shown) {
					throw new AssertionError("JEI has no category " + category);
				}
				context.waitTicks(10);
				SetupClientGameTest.shot(context, "jei_" + category);
				context.runOnClient(client -> client.gui.setScreen(null));
			}
			// the progress arrow of a machine leads to its recipes
			var pos = context.computeOnClient(client -> client.player.blockPosition());
			singleplayer.getServer().runCommand("tp @a " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " 0 20");
			singleplayer.getServer().runCommand("setblock " + pos.getX() + " " + pos.getY() + " " + (pos.getZ() + 2) + " hemicraft:macerator");
			context.waitTicks(20);
			singleplayer.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().openMenu(
				(net.minecraft.world.MenuProvider) server.overworld().getBlockEntity(pos.offset(0, 0, 2))));
			context.waitForScreen(dev.hemicraft.client.screen.MachineScreen.class);
			context.waitTicks(5);
			SetupClientGameTest.shot(context, "machine_screen");
			context.runOnClient(client -> {
				var machine = (dev.hemicraft.client.screen.MachineScreen) client.gui.screen();
				var arrow = machine.getMenu().layout().progress();
				int x = (machine.width - 176) / 2 + arrow.x() + 5;
				int y = (machine.height - machine.getMenu().layout().inventoryY() - 82) / 2 + arrow.y() + 5;
				machine.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(x, y, new net.minecraft.client.input.MouseButtonInfo(0, 0)), false);
			});
			context.waitTicks(10);
			if (context.computeOnClient(client -> client.gui.screen() instanceof dev.hemicraft.client.screen.MachineScreen)) {
				throw new AssertionError("the progress arrow did not open the recipes");
			}
			SetupClientGameTest.shot(context, "machine_recipes");
			context.runOnClient(client -> client.player.closeContainer());
			context.runOnClient(client -> client.gui.setScreen(null));
			context.runOnClient(client -> RecipeViewerHooks.showItem.test(dev.hemicraft.logistics.pipe.FacadeItem.of(net.minecraft.world.level.block.Blocks.STONE_BRICKS, 1), false));
			context.waitTicks(10);
			SetupClientGameTest.shot(context, "jei_facade");
			context.runOnClient(client -> client.gui.setScreen(null));
			context.runOnClient(client -> RecipeViewerHooks.showItem.test(new ItemStack(Materials.RESIN), false));
			context.waitTicks(10);
			SetupClientGameTest.shot(context, "jei_resin_info");
			context.runOnClient(client -> client.gui.setScreen(null));
		}
	}
}

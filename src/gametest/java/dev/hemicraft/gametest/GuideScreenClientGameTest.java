package dev.hemicraft.gametest;

import dev.hemicraft.client.guide.GuideBook;
import dev.hemicraft.client.guide.GuideScreen;
import dev.hemicraft.client.guide.RecipeScreen;
import dev.hemicraft.guide.GuideContent;
import dev.hemicraft.guide.GuideMarkdown;
import dev.hemicraft.materials.Materials;
import dev.hemicraft.processing.ProcessingContent;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * The Engineer's Manual (ADR-0029): every item it shows is registered, and the
 * screen opens on the reactor page; screenshot {@code guide}.
 */
public final class GuideScreenClientGameTest implements FabricClientGameTest {
	@Override
	@SuppressWarnings("try")
	public void runTest(ClientGameTestContext context) {
		List<GuideMarkdown.Page> en = context.computeOnClient(client -> GuideBook.load(client.getResourceManager(), "en_us"));
		if (en.size() < 20) {
			throw new AssertionError("expected 20+ pages, got " + en.size());
		}
		for (GuideMarkdown.Page page : en) {
			if (!GuideContent.CATEGORIES.contains(page.category())) {
				throw new AssertionError("page " + page.id() + " has unknown chapter " + page.category());
			}
			check(page.id(), page.icon());
			for (GuideMarkdown.Block block : page.blocks()) {
				if (block instanceof GuideMarkdown.Items items) {
					items.ids().forEach(id -> check(page.id(), id));
				}
			}
		}
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			context.waitFor(client -> client.level != null && client.player != null);
			context.waitTicks(5);
			context.runOnClient(client -> {
				GuideScreen screen = new GuideScreen();
				client.gui.setScreen(screen);
				en.stream().filter(p -> p.id().equals("reactor")).findFirst().ifPresent(screen::select);
			});
			context.waitTicks(5);
			SetupClientGameTest.shot(context, "guide");
			if (!context.computeOnClient(client -> client.player.getInventory().contains(stack -> stack.is(GuideContent.MANUAL)))) {
				throw new AssertionError("a new player has no manual");
			}
			context.runOnClient(client -> client.gui.setScreen(new RecipeScreen(null, ItemStack.EMPTY)));
			context.waitTicks(5);
			SetupClientGameTest.shot(context, "guide_recipes");
			context.runOnClient(client -> client.gui.setScreen(new RecipeScreen(null, new ItemStack(ProcessingContent.ELECTRONIC_CIRCUIT))));
			context.waitTicks(5);
			SetupClientGameTest.shot(context, "guide_recipe_circuit");
			context.clickScreenButton(RecipeScreen.USES);
			context.waitTicks(5);
			SetupClientGameTest.shot(context, "guide_recipe_uses");
			context.runOnClient(client -> client.gui.setScreen(new RecipeScreen(null, new ItemStack(Materials.IRON.dust))));
			context.waitTicks(5);
			SetupClientGameTest.shot(context, "guide_recipe_dust");
			context.runOnClient(client -> client.gui.setScreen(null));
		}
	}

	private static void check(String page, String id) {
		Identifier parsed = Identifier.tryParse(id);
		if (parsed == null || !BuiltInRegistries.ITEM.containsKey(parsed)) {
			throw new AssertionError("guide page " + page + " shows unknown item " + id);
		}
	}
}

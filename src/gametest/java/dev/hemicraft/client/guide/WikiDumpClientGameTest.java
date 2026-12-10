package dev.hemicraft.client.guide;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.hemicraft.core.registry.Reg;
import dev.hemicraft.energy.item.ElectricItem;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * Data for the wiki (docs/wiki/build_wiki.py): every item and recipe as JSON and sheets of item icons, each drawn on black
 * and on white so that the generator can cut them out. Run by hand; the files are in {@code wiki_dump} of the run folder.
 */
public final class WikiDumpClientGameTest implements FabricClientGameTest {
	private static final int COLUMNS = 20;
	private static final int ROWS = 11;
	private static final int CELL = 18;

	@Override
	@SuppressWarnings("try")
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			context.waitFor(client -> client.level != null && client.player != null);
			context.getInput().resizeWindow(1920, 1080);
			context.runOnClient(client -> client.options.guiScale().set(4));
			context.waitTicks(20);
			List<Item> items = context.computeOnClient(WikiDumpClientGameTest::dump);
			for (int page = 0; page * COLUMNS * ROWS < items.size(); page++) {
				List<Item> part = items.subList(page * COLUMNS * ROWS, Math.min(items.size(), (page + 1) * COLUMNS * ROWS));
				for (boolean white : new boolean[]{false, true}) {
					context.setScreen(() -> new Sheet(part, white ? 0xFFFFFFFF : 0xFF000000));
					context.waitTicks(3);
					context.takeScreenshot("icons_" + page + (white ? "_white" : "_black"));
				}
			}
			context.setScreen(() -> null);
		}
	}

	private static List<Item> dump(Minecraft client) {
		Set<Item> items = new LinkedHashSet<>(Reg.itemTabs().keySet());
		JsonArray recipes = new JsonArray();
		for (RecipeIndex.Entry entry : new RecipeIndex(client).all()) {
			JsonObject json = new JsonObject();
			json.addProperty("title", entry.title().getString());
			json.addProperty("station", id(entry.station()));
			json.addProperty("columns", entry.columns());
			json.addProperty("note", entry.note().getString());
			json.add("inputs", slots(entry.inputs(), items));
			json.add("outputs", slots(entry.outputs(), items));
			recipes.add(json);
		}
		JsonArray list = new JsonArray();
		List<Item> order = new ArrayList<>(items);
		for (Item item : order) {
			ItemStack stack = new ItemStack(item);
			JsonObject json = new JsonObject();
			json.addProperty("id", id(stack));
			json.addProperty("name", stack.getHoverName().getString());
			json.addProperty("class", item.getClass().getSimpleName());
			json.addProperty("stack", stack.getMaxStackSize());
			json.addProperty("durability", stack.getMaxDamage());
			json.addProperty("rarity", stack.getRarity().name());
			if (Reg.itemTabs().containsKey(item)) {
				json.addProperty("tab", Reg.itemTabs().get(item).id());
			}
			JsonArray tooltip = new JsonArray();
			List<Component> lines = stack.getTooltipLines(Item.TooltipContext.of(client.level), client.player, TooltipFlag.NORMAL);
			lines.stream().skip(1).map(Component::getString).filter(line -> !line.isBlank()).forEach(tooltip::add);
			json.add("tooltip", tooltip);
			if (item instanceof ElectricItem electric) {
				json.addProperty("capacity", electric.capacity());
				json.addProperty("tier", electric.tier().name());
			}
			if (item instanceof BlockItem block) {
				var state = block.getBlock().defaultBlockState();
				json.addProperty("block", block.getBlock().getClass().getSimpleName());
				json.addProperty("hardness", block.getBlock().defaultDestroyTime());
				json.addProperty("resistance", block.getBlock().getExplosionResistance());
				json.addProperty("light", state.getLightEmission());
				json.addProperty("tool", state.requiresCorrectToolForDrops());
				json.addProperty("entity", state.hasBlockEntity());
				JsonArray tags = new JsonArray();
				state.tags().map(tag -> tag.location().toString()).sorted().forEach(tags::add);
				json.add("tags", tags);
			}
			list.add(json);
		}
		JsonObject all = new JsonObject();
		all.add("items", list);
		all.add("recipes", recipes);
		try {
			Path folder = Files.createDirectories(Path.of("wiki_dump"));
			Files.writeString(folder.resolve("data.json"), new Gson().toJson(all));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		return order;
	}

	/** Per slot the accepted items (the first few) with their counts. */
	private static JsonArray slots(List<List<ItemStack>> slots, Set<Item> items) {
		JsonArray out = new JsonArray();
		for (List<ItemStack> slot : slots) {
			JsonArray accepted = new JsonArray();
			slot.stream().filter(stack -> !stack.isEmpty()).limit(8).forEach(stack -> {
				JsonObject json = new JsonObject();
				json.addProperty("id", id(stack));
				json.addProperty("count", stack.getCount());
				json.addProperty("name", stack.getHoverName().getString());
				accepted.add(json);
				items.add(stack.getItem());
			});
			out.add(accepted);
		}
		return out;
	}

	private static String id(ItemStack stack) {
		return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
	}

	private static final class Sheet extends Screen {
		private final List<Item> items;
		private final int color;

		private Sheet(List<Item> items, int color) {
			super(Component.empty());
			this.items = items;
			this.color = color;
		}

		@Override
		public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
			graphics.fill(0, 0, width, height, color);
			for (int i = 0; i < items.size(); i++) {
				graphics.fakeItem(new ItemStack(items.get(i)), i % COLUMNS * CELL + 1, i / COLUMNS * CELL + 1);
			}
		}
	}
}

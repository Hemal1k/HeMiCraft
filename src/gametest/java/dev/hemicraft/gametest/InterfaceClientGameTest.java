package dev.hemicraft.gametest;

import dev.hemicraft.client.guide.GuideScreen;
import dev.hemicraft.client.guide.RecipeScreen;
import dev.hemicraft.processing.ProcessingContent;
import dev.hemicraft.client.settings.SettingsScreen;
import java.util.List;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.ItemStack;

/**
 * Photographs the windows and menus of the game with a resource pack. Not part of the normal test run: needs the
 * environment variable {@value #VARIABLE} with the size of the interface (1 to 6).
 */
public final class InterfaceClientGameTest implements FabricClientGameTest {
	private static final String VARIABLE = "HC_INTERFACE";
	private static final List<String> MENUS = List.of("furnace", "crafting_table", "chest", "enchanting_table", "anvil", "brewing_stand", "stonecutter",
		"loom", "smithing_table", "cartography_table", "grindstone", "hopper", "dispenser", "crafter", "beacon", "shulker_box",
		"hemicraft:electric_furnace", "hemicraft:generator", "hemicraft:nuclear_reactor", "hemicraft:mfsu", "hemicraft:filler",
		"hemicraft:project_bench", "hemicraft:canning_machine", "hemicraft:bulk_crate");

	@Override
	@SuppressWarnings("try")
	public void runTest(ClientGameTestContext context) {
		String scale = System.getenv(VARIABLE);
		if (scale == null) {
			return;
		}
		int before = context.computeOnClient(client -> client.options.guiScale().get());
		int[] window = context.computeOnClient(client -> new int[] {client.getWindow().getScreenWidth(), client.getWindow().getScreenHeight()});
		context.getInput().resizeWindow(2560, 1440);
		context.runOnClient(client -> client.options.guiScale().set(Integer.parseInt(scale)));
		SetupClientGameTest.hud(context, true);
		context.waitTicks(60);
		screen(context, "title", () -> new TitleScreen(false));
		screen(context, "options", () -> new OptionsScreen(new TitleScreen(false), Minecraft.getInstance().options));
		screen(context, "video", () -> new VideoSettingsScreen(new TitleScreen(false), Minecraft.getInstance(), Minecraft.getInstance().options));
		screen(context, "settings", () -> new SettingsScreen(new TitleScreen(false)));
		screen(context, "worlds", () -> new SelectWorldScreen(new TitleScreen(false)));
		context.runOnClient(client -> CreateWorldScreen.openFresh(client, () -> { }));
		context.waitTicks(60);
		context.takeScreenshot("ui_create");
		context.setScreen(() -> new TitleScreen(false));
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			context.waitTicks(100);
			for (String command : List.of("gamemode survival @a", "xp set @a 25 levels", "xp set @a 30 points", "item replace entity @a hotbar.0 with diamond_sword", "give @a iron_ingot 32",
				"give @a lapis_lazuli 16", "give @a shield", "give @a bread 12", "item replace entity @a armor.chest with diamond_chestplate",
				"item replace entity @a weapon.offhand with torch 20", "effect give @a speed 600 0 true", "effect give @a night_vision 600 0 true", "damage @a 5",
				"bossbar add test \"Nuclear reactor\"", "bossbar set test players @a", "bossbar set test value 60", "bossbar set test color red",
				"recipe give @a *", "advancement grant @a only story/mine_stone", "time set 5000")) {
				singleplayer.getServer().runCommand(command);
			}
			context.waitTicks(400); // the messages are gone
			context.takeScreenshot("ui_hud");
			screen(context, "pause", () -> new PauseScreen(true));
			screen(context, "inventory", () -> new InventoryScreen(Minecraft.getInstance().player));
			screen(context, "advancements", () -> new AdvancementsScreen(Minecraft.getInstance().player.connection.getAdvancements()));
			for (String menu : MENUS) {
				open(context, singleplayer, menu);
			}
			screen(context, "guide", GuideScreen::new);
			screen(context, "recipes", () -> new RecipeScreen(null, new ItemStack(ProcessingContent.ELECTRONIC_CIRCUIT)));
			singleplayer.getServer().runCommand("gamemode creative @a");
			context.waitTicks(10);
			screen(context, "creative", () -> new CreativeModeInventoryScreen(Minecraft.getInstance().player, Minecraft.getInstance().player.connection.enabledFeatures(), true));
		}
		context.runOnClient(client -> client.options.guiScale().set(before));
		context.getInput().resizeWindow(window[0], window[1]);
	}

	private static void open(ClientGameTestContext context, TestSingleplayerContext singleplayer, String block) {
		String filled = switch (block) {
			case "furnace" -> "furnace{Items:[{Slot:0b,id:raw_iron,count:9},{Slot:1b,id:coal,count:5},{Slot:2b,id:iron_ingot,count:3}]}";
			case "chest", "shulker_box" -> block + "{Items:[{Slot:1b,id:diamond,count:9},{Slot:12b,id:\"hemicraft:electronic_circuit\",count:5}]}";
			case "hemicraft:electric_furnace" -> {
				singleplayer.getServer().runCommand("execute as @a at @s run setblock ~1 ~ ~2 hemicraft:creative_generator{tier:1}");
				yield block;
			}
			default -> block;
		};
		singleplayer.getServer().runCommand("execute as @a at @s run setblock ~ ~ ~2 " + filled);
		context.waitTicks(block.endsWith("furnace") ? 100 : 5);
		singleplayer.getServer().runOnServer(server -> {
			ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
			BlockPos pos = player.blockPosition().south(2);
			MenuProvider menu = player.level().getBlockState(pos).getMenuProvider(player.level(), pos);
			if (menu == null && !(player.level().getBlockEntity(pos) instanceof MenuProvider)) {
				return;
			}
			player.openMenu(menu != null ? menu : (MenuProvider) player.level().getBlockEntity(pos));
		});
		context.waitTicks(10);
		context.takeScreenshot("ui_" + block.replace("hemicraft:", "ui_"));
		context.runOnClient(client -> client.player.closeContainer());
	}

	private static void screen(ClientGameTestContext context, String name, Supplier<Screen> screen) {
		context.setScreen(screen);
		context.waitTicks(20);
		context.takeScreenshot("ui_" + name);
		context.setScreen(() -> null);
	}
}

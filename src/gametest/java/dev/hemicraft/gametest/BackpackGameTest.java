package dev.hemicraft.gametest;

import dev.hemicraft.backpack.BackpackContainer;
import dev.hemicraft.backpack.BackpackContent;
import dev.hemicraft.backpack.BackpackItem;
import dev.hemicraft.backpack.BackpackMenu;
import dev.hemicraft.backpack.BackpackModule;
import dev.hemicraft.backpack.BackpackModules;
import dev.hemicraft.backpack.BackpackTier;
import dev.hemicraft.processing.ProcessingContent;
import dev.hemicraft.tools.ToolsContent;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

/** Backpacks (ADR-0038): storage, modules and upgrades. */
public final class BackpackGameTest {
	private static Player player(GameTestHelper helper) {
		return helper.makeMockPlayer(GameType.SURVIVAL);
	}

	/** A charged backpack with {@code modules} in the player's first hotbar slot. */
	private static ItemStack pack(Player player, BackpackTier tier, BackpackModule... modules) {
		BackpackItem item = BackpackContent.BACKPACKS.get(tier);
		ItemStack stack = new ItemStack(item);
		item.setStoredEnergy(stack, 10_000);
		player.getInventory().setItem(0, stack);
		BackpackContainer contents = BackpackContainer.of(stack, player);
		for (int i = 0; i < modules.length; i++) {
			contents.setItem(i, new ItemStack(BackpackContent.MODULES.get(modules[i])));
		}
		return stack;
	}

	private static void run(GameTestHelper helper, Player player, ItemStack stack) {
		BackpackModules.run(stack, (BackpackItem) stack.getItem(), helper.getLevel(), player);
	}

	@GameTest
	public void upgradeKeepsContents(GameTestHelper helper) {
		Player player = player(helper);
		ItemStack stack = pack(player, BackpackTier.FIELD, BackpackModule.MAGNET);
		BackpackContainer.of(stack, player).store(new ItemStack(Items.DIAMOND, 7));
		SmithingRecipeInput input = new SmithingRecipeInput(new ItemStack(ProcessingContent.ADVANCED_CIRCUIT), stack,
			new ItemStack(ProcessingContent.ADVANCED_ALLOY));
		ItemStack upgraded = helper.getLevel().recipeAccess().getRecipeFor(RecipeType.SMITHING, input, helper.getLevel())
			.map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
		helper.assertTrue(upgraded.is(BackpackContent.BACKPACKS.get(BackpackTier.ENGINEER)), Component.literal("upgrade makes " + upgraded));
		BackpackContainer contents = BackpackContainer.of(upgraded, player);
		helper.assertValueEqual(contents.countItem(Items.DIAMOND), 7, "diamonds after the upgrade");
		helper.assertTrue(contents.getItem(0).is(BackpackContent.MODULES.get(BackpackModule.MAGNET)), Component.literal("module lost"));
		helper.assertValueEqual(((BackpackItem) upgraded.getItem()).getStoredEnergy(upgraded), 10_000L, "charge after the upgrade");
		helper.succeed();
	}

	@GameTest
	public void emptiesIntoChest(GameTestHelper helper) {
		Player player = player(helper);
		ItemStack stack = pack(player, BackpackTier.FIELD, BackpackModule.MAGNET);
		BackpackContainer contents = BackpackContainer.of(stack, player);
		contents.store(new ItemStack(Items.COBBLESTONE, 100));
		BlockPos pos = new BlockPos(1, 1, 1);
		helper.setBlock(pos, Blocks.CHEST);
		BackpackItem.empty(contents, ItemStorage.SIDED.find(helper.getLevel(), helper.absolutePos(pos), Direction.UP));
		helper.assertValueEqual(helper.getBlockEntity(pos, ChestBlockEntity.class).countItem(Items.COBBLESTONE), 100, "cobblestone in the chest");
		BackpackContainer reread = BackpackContainer.of(stack, player);
		helper.assertValueEqual(reread.countItem(Items.COBBLESTONE), 0, "cobblestone left in the backpack");
		helper.assertTrue(!reread.getItem(0).isEmpty(), Component.literal("modules stay"));
		helper.succeed();
	}

	@GameTest
	public void refusesOtherBoxes(GameTestHelper helper) {
		Player player = player(helper);
		BackpackContainer contents = BackpackContainer.of(pack(player, BackpackTier.CARBON), player);
		helper.assertValueEqual(contents.store(new ItemStack(BackpackContent.BACKPACKS.get(BackpackTier.FIELD))).getCount(), 1, "backpack refused");
		helper.assertValueEqual(contents.store(new ItemStack(Items.SHULKER_BOX)).getCount(), 1, "shulker box refused");
		helper.succeed();
	}

	@GameTest
	public void menuEndsWithTheBackpack(GameTestHelper helper) {
		Player player = player(helper);
		ItemStack stack = pack(player, BackpackTier.FIELD);
		BackpackMenu menu = new BackpackMenu(BackpackTier.FIELD, 1, player.getInventory(), BackpackContainer.of(stack, player));
		helper.assertTrue(menu.stillValid(player), Component.literal("open while carried"));
		player.getInventory().removeItem(0, 1);
		helper.assertFalse(menu.stillValid(player), Component.literal("closed once it is gone"));
		helper.succeed();
	}

	@GameTest
	public void sortingAndCompacting(GameTestHelper helper) {
		Player player = player(helper);
		ItemStack stack = pack(player, BackpackTier.ENGINEER, BackpackModule.SORTING, BackpackModule.COMPACTING);
		BackpackContainer.of(stack, player).store(new ItemStack(Items.IRON_INGOT, 2));
		player.getInventory().setItem(12, new ItemStack(Items.IRON_INGOT, 18));
		player.getInventory().setItem(13, new ItemStack(Items.DIRT, 5));
		run(helper, player, stack);
		helper.assertTrue(player.getInventory().getItem(12).isEmpty(), Component.literal("ingots go into the backpack"));
		helper.assertValueEqual(player.getInventory().getItem(13).getCount(), 5, "dirt stays, the backpack holds none");
		BackpackContainer contents = BackpackContainer.of(stack, player);
		helper.assertValueEqual(contents.countItem(Items.IRON_BLOCK), 2, "iron blocks pressed");
		helper.assertValueEqual(contents.countItem(Items.IRON_INGOT), 2, "ingots left");
		helper.succeed();
	}

	@GameTest
	public void feedsAndCharges(GameTestHelper helper) {
		Player player = player(helper);
		ItemStack stack = pack(player, BackpackTier.ENGINEER, BackpackModule.FEEDING, BackpackModule.CHARGING);
		BackpackContainer.of(stack, player).store(new ItemStack(Items.BREAD, 3));
		player.getFoodData().setFoodLevel(14);
		ItemStack drill = new ItemStack(ToolsContent.MINING_DRILL);
		player.getInventory().setItem(1, drill);
		run(helper, player, stack);
		helper.assertValueEqual(player.getFoodData().getFoodLevel(), 19, "food level after one bread");
		helper.assertValueEqual(BackpackContainer.of(stack, player).countItem(Items.BREAD), 2, "bread left");
		long charge = ToolsContent.MINING_DRILL.getStoredEnergy(drill);
		helper.assertTrue(charge > 0, Component.literal("drill charged"));
		helper.assertValueEqual(((BackpackItem) stack.getItem()).getStoredEnergy(stack), 10_000L - charge - 5, "energy used");
		helper.succeed();
	}
}

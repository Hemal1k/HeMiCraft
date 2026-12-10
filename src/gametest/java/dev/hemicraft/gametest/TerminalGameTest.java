package dev.hemicraft.gametest;

import dev.hemicraft.logistics.crafting.AutoCrafterBlockEntity;
import dev.hemicraft.logistics.LogisticsContent;
import dev.hemicraft.logistics.pipe.PipeType;
import dev.hemicraft.logistics.storage.BulkCrateBlockEntity;
import dev.hemicraft.logistics.terminal.TerminalBlockEntity;
import dev.hemicraft.logistics.terminal.TerminalContent;
import dev.hemicraft.logistics.terminal.TerminalMenu;
import dev.hemicraft.logistics.terminal.TerminalPackets.Action;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;

/** The storage terminal (ADR-0061). */
public final class TerminalGameTest {
	private static final BlockPos TERMINAL = new BlockPos(3, 2, 3);
	private static final BlockPos BARREL = TERMINAL.west();
	private static final BlockPos BEHIND = BARREL.west();
	private static final BlockPos FAR = TERMINAL.east(3);

	/** A barrel next to the terminal, a second one behind it, a third one at the end of a pipe. */
	private static TerminalMenu open(GameTestHelper helper, Player player) {
		helper.setBlock(BARREL, Blocks.BARREL);
		helper.setBlock(BEHIND, Blocks.BARREL);
		helper.setBlock(FAR, Blocks.BARREL);
		helper.setBlock(TERMINAL, TerminalContent.TERMINAL);
		helper.setBlock(TERMINAL.east(), LogisticsContent.ITEM_PIPES.get(PipeType.STONE));
		helper.setBlock(TERMINAL.east(2), LogisticsContent.ITEM_PIPES.get(PipeType.STONE));
		return (TerminalMenu) helper.getBlockEntity(TERMINAL, TerminalBlockEntity.class).createMenu(1, player.getInventory(), player);
	}

	private static Container barrel(GameTestHelper helper, BlockPos pos) {
		return helper.getBlockEntity(pos, BaseContainerBlockEntity.class);
	}

	private static void same(GameTestHelper helper, int found, int expected, String what) {
		helper.assertValueEqual(found, expected, Component.literal(what));
	}

	/** Crafting on request (ADR-0069): sticks from logs through planks, with two crafters that only hold the pattern. */
	@GameTest(maxTicks = 400)
	public void craftsOnRequest(GameTestHelper helper) {
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		TerminalMenu menu = open(helper, player);
		barrel(helper, BARREL).setItem(0, new ItemStack(Items.OAK_LOG, 4));
		helper.setBlock(TERMINAL.above(), LogisticsContent.AUTO_CRAFTER.block());
		helper.setBlock(TERMINAL.north(), LogisticsContent.AUTO_CRAFTER.block());
		AutoCrafterBlockEntity planks = helper.getBlockEntity(TERMINAL.above(), AutoCrafterBlockEntity.class);
		planks.setItem(0, new ItemStack(Items.OAK_LOG));
		planks.energy().setStored(1_000);
		AutoCrafterBlockEntity sticks = helper.getBlockEntity(TERMINAL.north(), AutoCrafterBlockEntity.class);
		sticks.setItem(0, new ItemStack(Items.OAK_PLANKS));
		sticks.setItem(3, new ItemStack(Items.OAK_PLANKS));
		sticks.energy().setStored(1_000);
		menu.act(Action.CRAFT_STACK, ItemVariant.of(Items.STICK));
		helper.runAfterDelay(5, () -> {
			same(helper, barrel(helper, BARREL).countItem(Items.OAK_LOG), 4, "a stack needs more logs than there are: nothing starts");
			menu.act(Action.CRAFT_ONE, ItemVariant.of(Items.STICK));
		});
		helper.succeedWhen(() -> {
			Container stored = barrel(helper, BARREL);
			same(helper, stored.countItem(Items.STICK), 4, "one craft of sticks");
			same(helper, stored.countItem(Items.OAK_PLANKS), 2, "the planks left over");
			same(helper, stored.countItem(Items.OAK_LOG), 3, "one log used");
			same(helper, planks.getItem(0).getCount(), 1, "the pattern stays");
		});
	}

	@GameTest
	public void takesFromEverywhere(GameTestHelper helper) {
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		TerminalMenu menu = open(helper, player);
		helper.setBlock(TERMINAL.above(), Blocks.FURNACE);
		barrel(helper, TERMINAL.above()).setItem(0, new ItemStack(Items.DIAMOND, 5));
		barrel(helper, BEHIND).setItem(3, new ItemStack(Items.DIAMOND, 10));
		barrel(helper, FAR).setItem(5, new ItemStack(Items.DIAMOND, 11));
		ItemVariant diamond = ItemVariant.of(Items.DIAMOND);
		menu.act(Action.TAKE_HALF, diamond);
		same(helper, menu.getCarried().getCount(), 11, "half of what barrels hold, not the furnace");
		menu.act(Action.PUT_ONE, ItemVariant.blank());
		menu.act(Action.PUT_ALL, ItemVariant.blank());
		helper.assertTrue(menu.getCarried().isEmpty(), Component.literal("all put back"));
		menu.act(Action.MOVE_STACK, diamond);
		same(helper, player.getInventory().countItem(Items.DIAMOND), 21, "moved");
		menu.act(Action.MOVE_STACK, diamond);
		same(helper, player.getInventory().countItem(Items.DIAMOND), 21, "nothing comes out of nothing");
		int slot = TerminalMenu.PLAYER_START;
		while (!menu.getSlot(slot).getItem().is(Items.DIAMOND)) {
			slot++;
		}
		menu.clicked(slot, 0, ContainerInput.QUICK_MOVE, player);
		same(helper, player.getInventory().countItem(Items.DIAMOND), 0, "shift-click puts away");
		same(helper, barrel(helper, BARREL).countItem(Items.DIAMOND) + barrel(helper, BEHIND).countItem(Items.DIAMOND)
			+ barrel(helper, FAR).countItem(Items.DIAMOND), 21, "stored again");
		helper.succeed();
	}

	@GameTest
	public void keepsWhatDoesNotFit(GameTestHelper helper) {
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		TerminalMenu menu = open(helper, player);
		for (BlockPos pos : List.of(BARREL, BEHIND, FAR)) {
			for (int slot = 0; slot < 27; slot++) {
				barrel(helper, pos).setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
			}
		}
		menu.setCarried(new ItemStack(Items.DIAMOND, 9));
		menu.act(Action.PUT_ALL, ItemVariant.blank());
		same(helper, menu.getCarried().getCount(), 9, "no room");
		for (int slot = 0; slot < 36; slot++) {
			player.getInventory().setItem(slot, new ItemStack(Items.DIRT, 64));
		}
		menu.act(Action.MOVE_STACK, ItemVariant.of(Items.COBBLESTONE));
		int stones = barrel(helper, BARREL).countItem(Items.COBBLESTONE) + barrel(helper, BEHIND).countItem(Items.COBBLESTONE)
			+ barrel(helper, FAR).countItem(Items.COBBLESTONE);
		same(helper, stones, 3 * 27 * 64, "goes back when the inventory is full");
		helper.succeed();
	}

	@GameTest
	public void craftsFromStorage(GameTestHelper helper) {
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		TerminalMenu menu = open(helper, player);
		barrel(helper, FAR).setItem(0, new ItemStack(Items.OAK_LOG, 40));
		List<ItemVariant> grid = new ArrayList<>(Collections.nCopies(9, ItemVariant.blank()));
		grid.set(4, ItemVariant.of(Items.OAK_LOG));
		menu.layOut(grid);
		menu.broadcastChanges();
		Item planks = Items.OAK_PLANKS;
		helper.assertTrue(menu.getSlot(TerminalMenu.RESULT).getItem().is(planks), Component.literal("result"));
		menu.clicked(TerminalMenu.RESULT, 0, ContainerInput.QUICK_MOVE, player);
		same(helper, player.getInventory().countItem(planks), 64, "one stack for a shift-click");
		same(helper, barrel(helper, FAR).countItem(Items.OAK_LOG), 23, "logs left");
		same(helper, menu.getSlot(4).getItem().getCount(), 1, "the pattern stays");
		menu.act(Action.CLEAR_GRID, ItemVariant.blank());
		same(helper, barrel(helper, FAR).countItem(Items.OAK_LOG), 24, "pattern put away");
		helper.succeed();
	}

	@GameTest
	public void emptyCratesLast(GameTestHelper helper) {
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		TerminalMenu menu = open(helper, player);
		helper.setBlock(TERMINAL.above(), LogisticsContent.BULK_CRATE);
		helper.setBlock(TERMINAL.below(), LogisticsContent.BULK_CRATE);
		BulkCrateBlockEntity empty = helper.getBlockEntity(TERMINAL.above(), BulkCrateBlockEntity.class);
		BulkCrateBlockEntity coal = helper.getBlockEntity(TERMINAL.below(), BulkCrateBlockEntity.class);
		try (Transaction transaction = Transaction.openOuter()) {
			coal.storage.insert(ItemVariant.of(Items.COAL), 100, transaction);
			transaction.commit();
		}
		for (Item item : List.of(Items.COAL, Items.FEATHER)) {
			menu.setCarried(new ItemStack(item, 20));
			menu.act(Action.PUT_ALL, ItemVariant.blank());
		}
		same(helper, (int) coal.storage.amount, 120, "coal goes to coal");
		same(helper, (int) empty.storage.amount, 0, "the empty crate stays free");
		ItemStack box = new ItemStack(Items.SHULKER_BOX);
		for (BlockPos pos : List.of(BARREL, BEHIND, FAR)) {
			helper.setBlock(pos, Blocks.SHULKER_BOX);
		}
		menu.setCarried(box);
		helper.runAfterDelay(1, () -> {
			menu.act(Action.PUT_ALL, ItemVariant.blank());
			same(helper, menu.getCarried().getCount(), 1, "no shulker box in a shulker box");
			helper.succeed();
		});
	}
}

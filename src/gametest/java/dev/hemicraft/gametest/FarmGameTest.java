package dev.hemicraft.gametest;

import dev.hemicraft.logistics.LogisticsContent;
import dev.hemicraft.logistics.farm.FarmingMachineBlockEntity;
import dev.hemicraft.materials.Materials;
import dev.hemicraft.materials.Resin;
import dev.hemicraft.materials.RubberLogBlock;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.LeavesBlock;

/** The farming machine (ADR-0059). */
public final class FarmGameTest {
	private static final BlockPos MACHINE = new BlockPos(4, 2, 4);

	private static FarmingMachineBlockEntity machine(GameTestHelper helper) {
		helper.setBlock(MACHINE, LogisticsContent.FARMING_MACHINE.block());
		FarmingMachineBlockEntity machine = helper.getBlockEntity(MACHINE, FarmingMachineBlockEntity.class);
		helper.onEachTick(() -> machine.energy().generate(machine.energy().capacity()));
		return machine;
	}

	private static int count(FarmingMachineBlockEntity machine, Item item) {
		return machine.countItem(item);
	}

	private static void tree(GameTestHelper helper, BlockPos base, Block log, Block leaves) {
		helper.setBlock(base.below(), Blocks.DIRT);
		for (int y = 0; y < 3; y++) {
			helper.setBlock(base.above(y), log);
		}
		for (BlockPos pos : BlockPos.betweenClosed(base.offset(-1, 3, -1), base.offset(1, 3, 1))) {
			helper.setBlock(pos, leaves.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1 + pos.distManhattan(base.above(3))));
		}
	}

	@GameTest(maxTicks = 700)
	public void harvestsAndPlants(GameTestHelper helper) {
		FarmingMachineBlockEntity machine = machine(helper);
		machine.setItem(0, new ItemStack(Items.CARROT, 5));
		helper.assertFalse(machine.canPlaceItem(0, new ItemStack(Items.STONE)), Component.literal("only plants go in"));
		BlockPos wheat = new BlockPos(1, 2, 3);
		BlockPos empty = new BlockPos(6, 2, 5);
		BlockPos bamboo = new BlockPos(3, 2, 1);
		BlockPos young = new BlockPos(1, 2, 2);
		helper.setBlock(wheat.below(), Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 7));
		helper.setBlock(young.below(), Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 7));
		helper.setBlock(empty.below(), Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 7));
		helper.setBlock(wheat, ((CropBlock) Blocks.WHEAT).getStateForAge(7));
		helper.setBlock(young, ((CropBlock) Blocks.WHEAT).getStateForAge(3));
		helper.setBlock(bamboo.below(), Blocks.DIRT);
		for (int y = 0; y < 3; y++) {
			helper.setBlock(bamboo.above(y), Blocks.BAMBOO);
		}
		helper.succeedWhen(() -> {
			helper.assertValueEqual(count(machine, Items.WHEAT), 1, "wheat");
			helper.assertValueEqual(count(machine, Items.BAMBOO), 2, "bamboo");
			helper.assertBlockPresent(Blocks.BAMBOO, bamboo);
			helper.assertBlockPresent(Blocks.WHEAT, wheat);
			helper.assertBlockPresent(Blocks.WHEAT, young);
			helper.assertBlockPresent(Blocks.CARROTS, empty);
		});
	}

	@GameTest(maxTicks = 900)
	public void fellsTreesAndTapsRubber(GameTestHelper helper) {
		FarmingMachineBlockEntity machine = machine(helper);
		BlockPos oak = new BlockPos(1, 2, 1);
		BlockPos rubber = new BlockPos(6, 2, 6);
		BlockPos house = new BlockPos(6, 2, 1);
		machine.setItem(0, new ItemStack(Items.OAK_SAPLING));
		tree(helper, oak, Blocks.OAK_LOG, Blocks.OAK_LEAVES);
		tree(helper, rubber, Materials.RUBBER_LOG, Materials.RUBBER_LEAVES);
		helper.setBlock(rubber.above(), Materials.RUBBER_LOG.defaultBlockState().setValue(RubberLogBlock.RESIN, Resin.WET));
		helper.setBlock(house, Blocks.OAK_LOG);
		helper.succeedWhen(() -> {
			helper.assertValueEqual(count(machine, Items.OAK_LOG), 3, "oak logs");
			helper.assertTrue(count(machine, Materials.RESIN) > 0, Component.literal("no resin"));
			helper.assertBlockPresent(Blocks.AIR, oak.above(3));
			helper.assertBlockPresent(Materials.RUBBER_LOG, rubber);
			helper.assertBlockPresent(Blocks.OAK_LOG, house);
		});
	}
}

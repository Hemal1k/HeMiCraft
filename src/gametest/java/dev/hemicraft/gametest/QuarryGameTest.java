package dev.hemicraft.gametest;

import dev.hemicraft.logistics.LogisticsContent;
import dev.hemicraft.logistics.crafting.AutoCrafterBlockEntity;
import dev.hemicraft.logistics.quarry.LandmarkBlock;
import dev.hemicraft.logistics.quarry.MiningWellBlockEntity;
import dev.hemicraft.logistics.quarry.QuarryBlockEntity;
import dev.hemicraft.tools.ToolsContent;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

/** Phase 6: quarry, landmarks, mining well and auto crafter. */
public final class QuarryGameTest {
	@GameTest(maxTicks = 400)
	public void miningWellDigsDownAndLaysPipe(GameTestHelper helper) {
		BlockPos well = new BlockPos(1, 4, 1);
		for (int y = 1; y <= 3; y++) {
			helper.setBlock(new BlockPos(1, y, 1), Blocks.STONE);
		}
		helper.setBlock(well, LogisticsContent.MINING_WELL.block());
		helper.setBlock(well.above(), Blocks.CHEST);
		MiningWellBlockEntity entity = helper.getBlockEntity(well, MiningWellBlockEntity.class);
		helper.onEachTick(() -> entity.energy().generate(entity.energy().capacity()));
		helper.succeedWhen(() -> {
			for (int y = 1; y <= 3; y++) {
				helper.assertBlockPresent(LogisticsContent.MINING_PIPE, new BlockPos(1, y, 1));
			}
			ChestBlockEntity chest = helper.getBlockEntity(well.above(), ChestBlockEntity.class);
			helper.assertTrue(chest.countItem(Items.COBBLESTONE) >= 3, Component.literal("cobblestone in the chest"));
		});
	}

	@GameTest(maxTicks = 400)
	public void scannerUpgradeMinesNearbyOres(GameTestHelper helper) {
		BlockPos well = new BlockPos(2, 4, 2);
		for (int y = 1; y <= 3; y++) {
			helper.setBlock(new BlockPos(2, y, 2), Blocks.STONE);
		}
		helper.setBlock(new BlockPos(4, 2, 3), Blocks.IRON_ORE);
		helper.setBlock(new BlockPos(0, 3, 2), Blocks.GOLD_ORE);
		helper.setBlock(well, LogisticsContent.MINING_WELL.block());
		helper.setBlock(well.above(), Blocks.CHEST);
		MiningWellBlockEntity entity = helper.getBlockEntity(well, MiningWellBlockEntity.class);
		ItemStack scanner = ToolsContent.OD_SCANNER.charge(new ItemStack(ToolsContent.OD_SCANNER));
		helper.assertTrue(entity.canPlaceItem(MiningWellBlockEntity.SCANNER_SLOT, scanner), Component.literal("scanner fits"));
		helper.assertFalse(entity.canPlaceItem(MiningWellBlockEntity.SCANNER_SLOT, new ItemStack(Items.DIRT)),
			Component.literal("only scanners"));
		entity.setItem(MiningWellBlockEntity.SCANNER_SLOT, scanner);
		helper.onEachTick(() -> entity.energy().generate(entity.energy().capacity()));
		helper.succeedWhen(() -> {
			helper.assertBlockPresent(Blocks.AIR, new BlockPos(4, 2, 3));
			helper.assertBlockPresent(Blocks.AIR, new BlockPos(0, 3, 2));
			ChestBlockEntity chest = helper.getBlockEntity(well.above(), ChestBlockEntity.class);
			helper.assertTrue(chest.countItem(Items.RAW_IRON) >= 1 && chest.countItem(Items.RAW_GOLD) >= 1,
				Component.literal("ores in the chest"));
			ItemStack used = entity.getItem(MiningWellBlockEntity.SCANNER_SLOT);
			helper.assertTrue(ToolsContent.OD_SCANNER.getStoredEnergy(used) < ToolsContent.OD_SCANNER.capacity(),
				Component.literal("scanner paid"));
		});
	}

	@GameTest(maxTicks = 100)
	public void brokenMiningWellPullsItsPipeUp(GameTestHelper helper) {
		BlockPos well = new BlockPos(1, 4, 1);
		helper.setBlock(well, LogisticsContent.MINING_WELL.block());
		for (int y = 1; y <= 3; y++) {
			helper.setBlock(new BlockPos(1, y, 1), LogisticsContent.MINING_PIPE);
		}
		helper.destroyBlock(well);
		for (int y = 1; y <= 3; y++) {
			helper.assertBlockNotPresent(LogisticsContent.MINING_PIPE, new BlockPos(1, y, 1));
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void landmarksMarkAnArea(GameTestHelper helper) {
		BlockPos corner = new BlockPos(1, 2, 1);
		helper.setBlock(corner, LogisticsContent.LANDMARK);
		helper.setBlock(new BlockPos(6, 2, 1), LogisticsContent.LANDMARK);
		helper.setBlock(new BlockPos(1, 2, 4), LogisticsContent.LANDMARK);
		LandmarkBlock.Area area = LandmarkBlock.findArea(helper.getLevel(), helper.absolutePos(corner));
		helper.assertTrue(area != null, Component.literal("area found"));
		helper.assertValueEqual(area.sizeX(), 6, "area width");
		helper.assertValueEqual(area.sizeZ(), 4, "area depth");
		helper.succeed();
	}

	@GameTest(maxTicks = 600)
	public void quarryBuildsFrameAndMinesInside(GameTestHelper helper) {
		for (BlockPos landmark : new BlockPos[] {new BlockPos(1, 2, 1), new BlockPos(5, 2, 1), new BlockPos(1, 2, 5)}) {
			helper.setBlock(landmark.below(), Blocks.STONE);
			helper.setBlock(landmark, LogisticsContent.LANDMARK);
		}
		for (int x = 2; x <= 4; x++) {
			for (int z = 2; z <= 4; z++) {
				helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
			}
		}
		helper.setBlock(new BlockPos(3, 2, 3), Blocks.DIRT);
		BlockPos quarryPos = new BlockPos(0, 2, 1);
		helper.setBlock(quarryPos, LogisticsContent.QUARRY.block());
		helper.setBlock(quarryPos.above(), Blocks.CHEST);
		QuarryBlockEntity quarry = helper.getBlockEntity(quarryPos, QuarryBlockEntity.class);
		helper.onEachTick(() -> quarry.energy().generate(quarry.energy().capacity()));
		helper.succeedWhen(() -> {
			helper.assertBlockPresent(LogisticsContent.FRAME, new BlockPos(1, 2, 1));
			helper.assertBlockPresent(LogisticsContent.FRAME, new BlockPos(5, 2, 5));
			helper.assertBlockPresent(LogisticsContent.FRAME, new BlockPos(3, 2, 5));
			helper.assertBlockNotPresent(Blocks.STONE, new BlockPos(3, 1, 3));
			helper.assertBlockNotPresent(Blocks.DIRT, new BlockPos(3, 2, 3));
			ChestBlockEntity chest = helper.getBlockEntity(quarryPos.above(), ChestBlockEntity.class);
			helper.assertTrue(chest.countItem(Items.COBBLESTONE) >= 9, Component.literal("cobblestone in the chest"));
			helper.assertTrue(chest.countItem(Items.DIRT) >= 1, Component.literal("dirt in the chest"));
		});
	}

	@GameTest(maxTicks = 100)
	public void brokenQuarryRemovesItsFrame(GameTestHelper helper) {
		BlockPos quarryPos = new BlockPos(3, 2, 0);
		helper.setBlock(quarryPos, LogisticsContent.QUARRY.block());
		QuarryBlockEntity quarry = helper.getBlockEntity(quarryPos, QuarryBlockEntity.class);
		helper.onEachTick(() -> quarry.energy().generate(quarry.energy().capacity()));
		helper.runAfterDelay(40, () -> {
			helper.assertTrue(quarry.stage() != QuarryBlockEntity.Stage.NEW, Component.literal("quarry started"));
			int[] area = quarry.area();
			BlockPos frame = new BlockPos(area[0], area[4], area[1]);
			helper.assertTrue(helper.getLevel().getBlockState(frame).is(LogisticsContent.FRAME), Component.literal("frame corner built"));
			helper.destroyBlock(quarryPos);
			helper.assertFalse(helper.getLevel().getBlockState(frame).is(LogisticsContent.FRAME), Component.literal("frame removed"));
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 200)
	public void autoCrafterKeepsThePattern(GameTestHelper helper) {
		BlockPos pos = new BlockPos(1, 1, 1);
		helper.setBlock(pos, LogisticsContent.AUTO_CRAFTER.block());
		AutoCrafterBlockEntity crafter = helper.getBlockEntity(pos, AutoCrafterBlockEntity.class);
		crafter.setItem(0, new ItemStack(Items.OAK_PLANKS, 3));
		crafter.setItem(3, new ItemStack(Items.OAK_PLANKS, 3));
		helper.onEachTick(() -> crafter.energy().generate(crafter.energy().capacity()));
		helper.runAfterDelay(100, () -> {
			helper.assertValueEqual(crafter.getItem(AutoCrafterBlockEntity.OUTPUT).getCount(), 8, "sticks crafted");
			helper.assertValueEqual(crafter.getItem(0).getCount(), 1, "pattern plank kept");
			helper.assertTrue(crafter.canPlaceItemThroughFace(0, new ItemStack(Items.OAK_PLANKS), null),
				Component.literal("pipes may top up the pattern"));
			helper.assertFalse(crafter.canPlaceItemThroughFace(1, new ItemStack(Items.OAK_PLANKS), null),
				Component.literal("pipes may not fill empty slots"));
			helper.succeed();
		});
	}
}

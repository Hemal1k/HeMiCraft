package dev.hemicraft.gametest;

import dev.hemicraft.logistics.LogisticsContent;
import dev.hemicraft.logistics.quarry.FillerBlockEntity;
import dev.hemicraft.logistics.quarry.FillerPattern;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

/** Phase 9 BuildCraft filler (ADR-0026): landmarks mark a 4 x 3 x 4 box from (1, 1, 1) to (4, 3, 4). */
public final class FillerGameTest {
	private static final BlockPos FILLER = new BlockPos(1, 1, 0);

	private static FillerBlockEntity filler(GameTestHelper helper, FillerPattern pattern) {
		helper.setBlock(new BlockPos(1, 1, 1), LogisticsContent.LANDMARK);
		helper.setBlock(new BlockPos(4, 1, 1), LogisticsContent.LANDMARK);
		helper.setBlock(new BlockPos(1, 1, 4), LogisticsContent.LANDMARK);
		helper.setBlock(new BlockPos(1, 3, 1), LogisticsContent.LANDMARK);
		helper.setBlock(FILLER, LogisticsContent.FILLER.block());
		FillerBlockEntity filler = helper.getBlockEntity(FILLER, FillerBlockEntity.class);
		filler.setPattern(pattern);
		helper.onEachTick(() -> filler.energy().generate(filler.energy().capacity()));
		return filler;
	}

	@GameTest(maxTicks = 400)
	public void boxPatternBuildsAShell(GameTestHelper helper) {
		FillerBlockEntity filler = filler(helper, FillerPattern.BOX);
		filler.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
		helper.assertFalse(filler.canPlaceItem(1, new ItemStack(Items.STICK)), "only blocks go in");
		helper.succeedWhen(() -> {
			helper.assertTrue(filler.done(), "filler finished");
			helper.assertBlockPresent(Blocks.COBBLESTONE, new BlockPos(1, 1, 1));
			helper.assertBlockPresent(Blocks.COBBLESTONE, new BlockPos(4, 3, 4));
			helper.assertBlockPresent(Blocks.COBBLESTONE, new BlockPos(2, 3, 3));
			helper.assertBlockPresent(Blocks.AIR, new BlockPos(2, 2, 2));
			helper.assertBlockPresent(Blocks.AIR, new BlockPos(3, 2, 3));
			// 4 x 3 x 4 = 48 cells minus a 2 x 1 x 2 hollow core = 44 blocks used.
			helper.assertValueEqual(filler.getItem(0).getCount(), 64 - 44, "cobblestone left");
		});
	}

	@GameTest(maxTicks = 400)
	public void clearPatternEmptiesTheBox(GameTestHelper helper) {
		for (int x = 2; x <= 3; x++) {
			for (int z = 2; z <= 3; z++) {
				helper.setBlock(new BlockPos(x, 2, z), Blocks.STONE);
			}
		}
		helper.setBlock(FILLER.above(), Blocks.CHEST);
		FillerBlockEntity filler = filler(helper, FillerPattern.CLEAR);
		helper.succeedWhen(() -> {
			helper.assertTrue(filler.done(), "filler finished");
			for (int x = 2; x <= 3; x++) {
				for (int z = 2; z <= 3; z++) {
					helper.assertBlockPresent(Blocks.AIR, new BlockPos(x, 2, z));
				}
			}
			ChestBlockEntity chest = helper.getBlockEntity(FILLER.above(), ChestBlockEntity.class);
			helper.assertValueEqual(chest.countItem(Items.COBBLESTONE), 4, "cobblestone collected");
		});
	}

	@GameTest(maxTicks = 100)
	public void noLandmarksNoWork(GameTestHelper helper) {
		helper.setBlock(FILLER, LogisticsContent.FILLER.block());
		FillerBlockEntity filler = helper.getBlockEntity(FILLER, FillerBlockEntity.class);
		filler.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
		helper.onEachTick(() -> filler.energy().generate(filler.energy().capacity()));
		helper.runAfterDelay(40, () -> {
			helper.assertFalse(filler.hasArea(), "no area without landmarks");
			helper.assertValueEqual(filler.getItem(0).getCount(), 64, "nothing placed");
			helper.succeed();
		});
	}
}

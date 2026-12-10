package dev.hemicraft.gametest;

import dev.hemicraft.matter.MassFabricatorBlockEntity;
import dev.hemicraft.matter.MatterContent;
import dev.hemicraft.processing.ProcessingContent;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/** Phase 9 mass fabricator and UU matter (ADR-0022). The tests fill the buffer and tick the machine by hand. */
public final class MatterGameTest {
	private static final BlockPos FABRICATOR = new BlockPos(1, 1, 1);

	private static MassFabricatorBlockEntity fabricator(GameTestHelper helper) {
		helper.setBlock(FABRICATOR, MatterContent.MASS_FABRICATOR.block());
		return helper.getBlockEntity(FABRICATOR, MassFabricatorBlockEntity.class);
	}

	private static void fullTick(GameTestHelper helper, MassFabricatorBlockEntity fabricator) {
		fabricator.energy().setStored(MassFabricatorBlockEntity.CAPACITY);
		fabricator.serverTick(helper.getLevel());
	}

	@GameTest
	public void energyBecomesUuMatter(GameTestHelper helper) {
		MassFabricatorBlockEntity fabricator = fabricator(helper);
		long ticks = (MassFabricatorBlockEntity.COST + MassFabricatorBlockEntity.CAPACITY - 1) / MassFabricatorBlockEntity.CAPACITY;
		for (long i = 0; i < ticks - 1; i++) {
			fullTick(helper, fabricator);
		}
		helper.assertTrue(fabricator.getItem(MassFabricatorBlockEntity.OUTPUT_SLOT).isEmpty(), "no UU matter before 1M EU");
		fullTick(helper, fabricator);
		helper.assertTrue(fabricator.getItem(MassFabricatorBlockEntity.OUTPUT_SLOT).is(MatterContent.UU_MATTER), "UU matter after 1M EU");
		helper.assertValueEqual(fabricator.work(), ticks * MassFabricatorBlockEntity.CAPACITY - MassFabricatorBlockEntity.COST,
			"leftover work");
		helper.succeed();
	}

	@GameTest
	public void scrapAmplifies(GameTestHelper helper) {
		MassFabricatorBlockEntity fabricator = fabricator(helper);
		fabricator.setItem(MassFabricatorBlockEntity.AMPLIFIER_SLOT, new ItemStack(ProcessingContent.SCRAP, 2));
		fullTick(helper, fabricator);
		helper.assertValueEqual(fabricator.getItem(MassFabricatorBlockEntity.AMPLIFIER_SLOT).getCount(), 1, "one scrap used");
		helper.assertValueEqual(fabricator.amplifier(), 0, "amplifier points left");
		helper.assertValueEqual(fabricator.work(),
			MassFabricatorBlockEntity.CAPACITY + (long) MassFabricatorBlockEntity.SCRAP_AMPLIFIER * (MassFabricatorBlockEntity.AMPLIFIED_FACTOR - 1),
			"work after one amplified tick");
		helper.succeed();
	}

	@GameTest
	public void redstoneStopsIt(GameTestHelper helper) {
		MassFabricatorBlockEntity fabricator = fabricator(helper);
		helper.setBlock(new BlockPos(2, 1, 1), Blocks.REDSTONE_BLOCK);
		fullTick(helper, fabricator);
		helper.assertValueEqual(fabricator.work(), 0L, "work while powered");
		helper.assertValueEqual(fabricator.energy().stored(), MassFabricatorBlockEntity.CAPACITY, "energy kept while powered");
		helper.succeed();
	}
}

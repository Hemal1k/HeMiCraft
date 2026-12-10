package dev.hemicraft.gametest;

import dev.hemicraft.logistics.LogisticsContent;
import dev.hemicraft.logistics.engine.CombustionEngineBlockEntity;
import dev.hemicraft.logistics.engine.RedstoneEngineBlockEntity;
import dev.hemicraft.logistics.oil.OilContent;
import dev.hemicraft.logistics.oil.RefineryBlockEntity;
import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.energy.EnergyContent;
import dev.hemicraft.energy.cable.CableType;
import dev.hemicraft.energy.generator.CreativeGeneratorBlockEntity;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;

/** Phase 6: BuildCraft-style engines producing EU. */
public final class EngineGameTest {
	private static final BlockPos ENGINE = new BlockPos(1, 1, 1);

	@GameTest(maxTicks = 200)
	public void redstoneEngineNeedsSignal(GameTestHelper helper) {
		helper.setBlock(ENGINE, LogisticsContent.REDSTONE_ENGINE.block());
		RedstoneEngineBlockEntity engine = helper.getBlockEntity(ENGINE, RedstoneEngineBlockEntity.class);
		helper.runAfterDelay(40, () -> {
			helper.assertValueEqual(engine.energy().stored(), 0L, "EU without a signal");
			helper.setBlock(ENGINE.above(), Blocks.REDSTONE_BLOCK);
			helper.succeedWhen(() -> helper.assertTrue(engine.energy().stored() > 0, Component.literal("engine produced EU")));
		});
	}

	@GameTest(maxTicks = 1400)
	public void redstoneEngineNeverOverheats(GameTestHelper helper) {
		helper.setBlock(ENGINE, LogisticsContent.REDSTONE_ENGINE.block());
		helper.setBlock(ENGINE.above(), Blocks.REDSTONE_BLOCK);
		RedstoneEngineBlockEntity engine = helper.getBlockEntity(ENGINE, RedstoneEngineBlockEntity.class);
		engine.energy().generate(engine.energy().capacity());
		helper.runAfterDelay(1300, () -> {
			helper.assertFalse(engine.overheated(), Component.literal("redstone engine overheated"));
			helper.assertTrue(engine.heat() > 200, Component.literal("engine strained, heat " + (int) engine.heat()));
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 200)
	public void combustionEngineBurnsFuelFromBuckets(GameTestHelper helper) {
		helper.setBlock(ENGINE, LogisticsContent.COMBUSTION_ENGINE.block());
		CombustionEngineBlockEntity engine = helper.getBlockEntity(ENGINE, CombustionEngineBlockEntity.class);
		engine.setItem(CombustionEngineBlockEntity.INPUT_SLOT, new ItemStack(OilContent.FUEL.bucket()));
		helper.succeedWhen(() -> {
			helper.assertTrue(engine.getItem(CombustionEngineBlockEntity.OUTPUT_SLOT).is(Items.BUCKET),
				Component.literal("empty bucket in the output slot"));
			helper.assertTrue(engine.fuel.amount < FluidConstants.BUCKET, Component.literal("fuel is burning"));
			helper.assertTrue(engine.energy().stored() > 0, Component.literal("engine produced EU"));
		});
	}

	@GameTest(maxTicks = 1200)
	public void combustionEngineWithoutWaterOverheatsAndStops(GameTestHelper helper) {
		helper.setBlock(ENGINE, LogisticsContent.COMBUSTION_ENGINE.block());
		CombustionEngineBlockEntity engine = helper.getBlockEntity(ENGINE, CombustionEngineBlockEntity.class);
		engine.fuel.variant = FluidVariant.of(OilContent.OIL.source());
		engine.fuel.amount = 4 * FluidConstants.BUCKET;
		helper.succeedWhen(() -> {
			helper.assertTrue(engine.overheated(), Component.literal("engine overheated, heat " + (int) engine.heat()));
			helper.assertBlockPresent(LogisticsContent.COMBUSTION_ENGINE.block(), ENGINE);
		});
	}

	@GameTest(maxTicks = 1000)
	public void waterKeepsCombustionEngineCool(GameTestHelper helper) {
		helper.setBlock(ENGINE, LogisticsContent.COMBUSTION_ENGINE.block());
		CombustionEngineBlockEntity engine = helper.getBlockEntity(ENGINE, CombustionEngineBlockEntity.class);
		engine.fuel.variant = FluidVariant.of(OilContent.OIL.source());
		engine.fuel.amount = 4 * FluidConstants.BUCKET;
		engine.coolant.variant = FluidVariant.of(Fluids.WATER);
		engine.coolant.amount = 4 * FluidConstants.BUCKET;
		helper.runAfterDelay(900, () -> {
			helper.assertFalse(engine.overheated(), Component.literal("cooled engine overheated"));
			helper.assertTrue(engine.coolant.amount < 4 * FluidConstants.BUCKET, Component.literal("water used as coolant"));
			helper.succeed();
		});
	}

	/** IC2 upgrades in a machine that came from BuildCraft (ADR-0064): an overclocker refines a bucket in 70 ticks instead of 100. */
	@GameTest(maxTicks = 200)
	public void overclockedRefineryIsFaster(GameTestHelper helper) {
		helper.setBlock(new BlockPos(1, 1, 3), EnergyContent.CREATIVE_GENERATOR.block());
		helper.getBlockEntity(new BlockPos(1, 1, 3), CreativeGeneratorBlockEntity.class).setTier(EnergyTier.LV);
		helper.setBlock(new BlockPos(1, 1, 2), EnergyContent.CABLES.get(CableType.TIN));
		helper.setBlock(ENGINE, LogisticsContent.REFINERY.block());
		RefineryBlockEntity refinery = helper.getBlockEntity(ENGINE, RefineryBlockEntity.class);
		refinery.setItem(4, new ItemStack(dev.hemicraft.processing.ProcessingContent.upgrade(dev.hemicraft.machine.UpgradeItem.Type.OVERCLOCKER)));
		refinery.setItem(RefineryBlockEntity.OIL_IN, new ItemStack(OilContent.OIL.bucket()));
		refinery.setItem(RefineryBlockEntity.FUEL_IN, new ItemStack(Items.BUCKET));
		helper.runAtTickTime(90, () -> {
			helper.assertTrue(refinery.getItem(RefineryBlockEntity.FUEL_OUT).is(OilContent.FUEL.bucket()), Component.literal("fuel bucket filled in time"));
			helper.succeed();
		});
	}

	@GameTest
	public void transformerUpgradeRaisesTheQuarrysTier(GameTestHelper helper) {
		helper.setBlock(ENGINE, LogisticsContent.QUARRY.block());
		dev.hemicraft.logistics.quarry.QuarryBlockEntity quarry = helper.getBlockEntity(ENGINE, dev.hemicraft.logistics.quarry.QuarryBlockEntity.class);
		quarry.setItem(9, new ItemStack(dev.hemicraft.processing.ProcessingContent.upgrade(dev.hemicraft.machine.UpgradeItem.Type.TRANSFORMER)));
		helper.runAfterDelay(2, () -> {
			helper.assertValueEqual(quarry.energy().inputTier(), EnergyTier.HV, Component.literal("tier"));
			helper.assertTrue(quarry.canPlaceItem(10, new ItemStack(dev.hemicraft.processing.ProcessingContent.upgrade(dev.hemicraft.machine.UpgradeItem.Type.OVERCLOCKER))),
				Component.literal("upgrade slot"));
			helper.assertFalse(quarry.canPlaceItem(10, new ItemStack(Items.DIRT)), Component.literal("only upgrades"));
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 300)
	public void refineryTurnsOilIntoFuel(GameTestHelper helper) {
		helper.setBlock(new BlockPos(1, 1, 3), EnergyContent.CREATIVE_GENERATOR.block());
		helper.getBlockEntity(new BlockPos(1, 1, 3), CreativeGeneratorBlockEntity.class).setTier(EnergyTier.LV);
		helper.setBlock(new BlockPos(1, 1, 2), EnergyContent.CABLES.get(CableType.TIN));
		helper.setBlock(ENGINE, LogisticsContent.REFINERY.block());
		RefineryBlockEntity refinery = helper.getBlockEntity(ENGINE, RefineryBlockEntity.class);
		refinery.setItem(RefineryBlockEntity.OIL_IN, new ItemStack(OilContent.OIL.bucket()));
		refinery.setItem(RefineryBlockEntity.FUEL_IN, new ItemStack(Items.BUCKET));
		helper.succeedWhen(() -> {
			helper.assertTrue(refinery.getItem(RefineryBlockEntity.FUEL_OUT).is(OilContent.FUEL.bucket()), Component.literal("fuel bucket filled"));
			helper.assertTrue(refinery.getItem(RefineryBlockEntity.OIL_OUT).is(Items.BUCKET), Component.literal("oil bucket emptied"));
		});
	}
}

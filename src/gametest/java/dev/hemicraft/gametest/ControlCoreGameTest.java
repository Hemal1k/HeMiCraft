package dev.hemicraft.gametest;

import dev.hemicraft.energy.storage.StorageTier;
import dev.hemicraft.api.redstone.RedstoneInput;
import dev.hemicraft.energy.EnergyContent;
import dev.hemicraft.energy.cable.CableBlock;
import dev.hemicraft.energy.cable.CableType;
import dev.hemicraft.machine.MachineBlockEntity;
import dev.hemicraft.processing.ProcessingContent;
import dev.hemicraft.redstone.RedstoneContent;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** 3.1 (ADR-0066): insulated cables with a control core carry signals to the machines on them. */
public final class ControlCoreGameTest {
	private static final BlockPos SOURCE = new BlockPos(0, 1, 2);
	private static final BlockPos MACHINE = new BlockPos(5, 1, 2);

	/** A redstone block, four insulated copper cables and an electric furnace in a row. */
	private static void line(GameTestHelper helper, boolean core) {
		for (int x = 1; x <= 4; x++) {
			helper.setBlock(new BlockPos(x, 1, 2), EnergyContent.CABLES.get(CableType.INSULATED_COPPER).defaultBlockState().setValue(CableBlock.CORE, core));
		}
		helper.setBlock(MACHINE, ProcessingContent.ELECTRIC_FURNACE.block());
		helper.setBlock(SOURCE, Blocks.REDSTONE_BLOCK);
	}

	private static boolean powered(GameTestHelper helper) {
		return RedstoneInput.powered(helper.getLevel(), helper.absolutePos(MACHINE));
	}

	@GameTest(maxTicks = 40)
	public void coreCarriesRedstoneToAMachine(GameTestHelper helper) {
		line(helper, true);
		helper.succeedWhen(() -> helper.assertTrue(powered(helper), Component.literal("the furnace should hear the redstone block")));
	}

	@GameTest(maxTicks = 40)
	public void cableWithoutCoreCarriesNoSignal(GameTestHelper helper) {
		line(helper, false);
		helper.runAfterDelay(10, () -> {
			helper.assertFalse(powered(helper), Component.literal("a plain cable carries no signal"));
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 40)
	public void machineHearsOnlyItsChannel(GameTestHelper helper) {
		line(helper, true);
		MachineBlockEntity machine = helper.getBlockEntity(MACHINE, MachineBlockEntity.class);
		machine.setControlChannel(DyeColor.RED.ordinal());
		helper.runAfterDelay(10, () -> {
			helper.assertFalse(powered(helper), Component.literal("redstone is channel white, the machine listens to red"));
			machine.setControlChannel(DyeColor.WHITE.ordinal());
			helper.assertTrue(powered(helper), Component.literal("white is plain redstone"));
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 40)
	public void fullStorageLightsTheTopChannel(GameTestHelper helper) {
		line(helper, true);
		helper.setBlock(SOURCE, EnergyContent.STORAGE.get(StorageTier.BATBOX).block());
		MachineBlockEntity storage = helper.getBlockEntity(SOURCE, MachineBlockEntity.class);
		storage.energy().setStored(storage.energy().capacity());
		helper.getBlockEntity(MACHINE, MachineBlockEntity.class).setControlChannel(DyeColor.BLACK.ordinal());
		helper.succeedWhen(() -> helper.assertTrue(powered(helper), Component.literal("a full BatBox lights channel black")));
	}

	@GameTest
	public void redAlloyWireMakesACoreAndBreakingDropsIt(GameTestHelper helper) {
		BlockPos cable = new BlockPos(2, 1, 2);
		helper.setBlock(cable, EnergyContent.CABLES.get(CableType.INSULATED_GOLD));
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		ItemStack wire = new ItemStack(RedstoneContent.RED_ALLOY_WIRE.item(), 2);
		player.setItemInHand(InteractionHand.MAIN_HAND, wire);
		BlockPos absolute = helper.absolutePos(cable);
		helper.getLevel().getBlockState(absolute).useItemOn(wire, helper.getLevel(), player, InteractionHand.MAIN_HAND,
			new BlockHitResult(Vec3.atCenterOf(absolute), Direction.UP, absolute, false));
		helper.assertBlockProperty(cable, CableBlock.CORE, true);
		helper.assertValueEqual(wire.getCount(), 1, Component.literal("one wire used"));
		helper.getLevel().destroyBlock(absolute, true);
		helper.assertItemEntityPresent(RedstoneContent.RED_ALLOY_WIRE.item(), cable, 2.0);
		helper.succeed();
	}
}

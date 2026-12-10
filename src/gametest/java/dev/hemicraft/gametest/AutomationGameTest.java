package dev.hemicraft.gametest;

import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.ChestBlock;
import dev.hemicraft.automation.ActuatorBlock;
import dev.hemicraft.automation.AutomationContent;
import dev.hemicraft.automation.DeployerBlockEntity;
import dev.hemicraft.automation.FrameMotorBlockEntity;
import dev.hemicraft.machine.DirectionalMachineBlock;
import dev.hemicraft.logistics.LogisticsContent;
import dev.hemicraft.logistics.pipe.AbstractPipeBlock;
import dev.hemicraft.logistics.pipe.PipeBlockEntity;
import dev.hemicraft.logistics.pipe.PipeGate;
import dev.hemicraft.logistics.pipe.PipeType;
import dev.hemicraft.logistics.pipe.TravellingItem;
import dev.hemicraft.redstone.RedstoneContent;
import dev.hemicraft.redstone.lamp.LampBlock;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

/** Phase 8: block breaker and deployer (ADR-0017), pipe gate (ADR-0018), frames (ADR-0019). */
public final class AutomationGameTest {
	private static final BlockPos MACHINE = new BlockPos(1, 2, 1);

	@GameTest(maxTicks = 100)
	public void breakerBreaksIntoChestBehind(GameTestHelper helper) {
		helper.setBlock(MACHINE, AutomationContent.BLOCK_BREAKER.defaultBlockState().setValue(ActuatorBlock.FACING, Direction.EAST));
		helper.setBlock(MACHINE.east(), Blocks.COBBLESTONE);
		helper.setBlock(MACHINE.west(), Blocks.CHEST);
		helper.runAfterDelay(5, () -> {
			helper.assertBlockPresent(Blocks.COBBLESTONE, MACHINE.east());
			helper.setBlock(MACHINE.above(), Blocks.REDSTONE_BLOCK);
			helper.succeedWhen(() -> {
				helper.assertBlockPresent(Blocks.AIR, MACHINE.east());
				ChestBlockEntity chest = helper.getBlockEntity(MACHINE.west(), ChestBlockEntity.class);
				helper.assertTrue(chest.getItem(0).is(Items.COBBLESTONE), Component.literal("cobblestone in the chest"));
			});
		});
	}

	@GameTest(maxTicks = 100)
	public void breakerPlacedNextToSignalWorks(GameTestHelper helper) {
		helper.setBlock(MACHINE.above(), Blocks.REDSTONE_BLOCK);
		helper.setBlock(MACHINE.east(), Blocks.COBBLESTONE);
		helper.setBlock(MACHINE, AutomationContent.BLOCK_BREAKER.defaultBlockState().setValue(ActuatorBlock.FACING, Direction.EAST));
		helper.succeedWhen(() -> helper.assertBlockPresent(Blocks.AIR, MACHINE.east()));
	}

	@GameTest(maxTicks = 100)
	public void breakerSparesBedrock(GameTestHelper helper) {
		helper.setBlock(MACHINE, AutomationContent.BLOCK_BREAKER.defaultBlockState().setValue(ActuatorBlock.FACING, Direction.EAST));
		helper.setBlock(MACHINE.east(), Blocks.BEDROCK);
		helper.setBlock(MACHINE.above(), Blocks.REDSTONE_BLOCK);
		helper.runAfterDelay(10, () -> {
			helper.assertBlockPresent(Blocks.BEDROCK, MACHINE.east());
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void deployerPlacesBlockOnRisingEdge(GameTestHelper helper) {
		helper.setBlock(MACHINE, AutomationContent.DEPLOYER.defaultBlockState().setValue(ActuatorBlock.FACING, Direction.EAST));
		helper.setBlock(MACHINE.east(2), Blocks.STONE);
		DeployerBlockEntity deployer = helper.getBlockEntity(MACHINE, DeployerBlockEntity.class);
		deployer.setItem(0, new ItemStack(Items.OAK_PLANKS, 4));
		helper.setBlock(MACHINE.above(), Blocks.REDSTONE_BLOCK);
		helper.succeedWhen(() -> {
			helper.assertBlockPresent(Blocks.OAK_PLANKS, MACHINE.east());
			helper.assertValueEqual(deployer.getItem(0).getCount(), 3, "planks left");
		});
	}

	@GameTest(maxTicks = 100)
	public void deployerBoneMealsSapling(GameTestHelper helper) {
		helper.setBlock(MACHINE.east().below(), Blocks.GRASS_BLOCK);
		helper.setBlock(MACHINE.east(), Blocks.OAK_SAPLING);
		helper.setBlock(MACHINE, AutomationContent.DEPLOYER.defaultBlockState().setValue(ActuatorBlock.FACING, Direction.EAST));
		DeployerBlockEntity deployer = helper.getBlockEntity(MACHINE, DeployerBlockEntity.class);
		deployer.setItem(0, new ItemStack(Items.BONE_MEAL, 8));
		helper.setBlock(MACHINE.above(), Blocks.REDSTONE_BLOCK);
		helper.succeedWhen(() -> helper.assertValueEqual(deployer.getItem(0).getCount(), 7, "bone meal used once"));
	}

	// --- Pipe gate (ADR-0018) ---------------------------------------------------------------------------------------

	private static PipeBlockEntity gatedLine(GameTestHelper helper, PipeGate gate) {
		helper.setBlock(new BlockPos(0, 1, 1), Blocks.CHEST);
		for (int x = 1; x <= 3; x++) {
			helper.setBlock(new BlockPos(x, 1, 1), LogisticsContent.ITEM_PIPES.get(PipeType.COBBLESTONE));
		}
		helper.setBlock(new BlockPos(4, 1, 1), Blocks.CHEST);
		BlockPos gated = new BlockPos(2, 1, 1);
		helper.setBlock(gated, helper.getBlockState(gated).setValue(AbstractPipeBlock.GATE, gate));
		return helper.getBlockEntity(new BlockPos(1, 1, 1), PipeBlockEntity.class);
	}

	private static void send(GameTestHelper helper, PipeBlockEntity pipe) {
		pipe.receive(helper.getLevel(), new TravellingItem(new ItemStack(Items.COBBLESTONE), Direction.WEST, null, 0.0F, PipeType.EXTRACT_SPEED));
	}

	@GameTest(maxTicks = 200)
	public void pipeGateSensorSignalsWhileCarrying(GameTestHelper helper) {
		PipeBlockEntity first = gatedLine(helper, PipeGate.SENSOR);
		BlockPos lamp = new BlockPos(2, 1, 2);
		helper.setBlock(lamp, RedstoneContent.LAMPS.get(DyeColor.RED));
		boolean[] sawLit = {false};
		helper.onEachTick(() -> sawLit[0] |= helper.getBlockState(lamp).getValue(LampBlock.LIT));
		send(helper, first);
		helper.succeedWhen(() -> {
			ChestBlockEntity target = helper.getBlockEntity(new BlockPos(4, 1, 1), ChestBlockEntity.class);
			helper.assertValueEqual(target.countItem(Items.COBBLESTONE), 1, "item arrived");
			helper.assertTrue(sawLit[0], Component.literal("lamp lit while the item passed"));
			helper.assertBlockProperty(lamp, LampBlock.LIT, false);
		});
	}

	@GameTest(maxTicks = 300)
	public void pipeGateValveClosesWhilePowered(GameTestHelper helper) {
		PipeBlockEntity first = gatedLine(helper, PipeGate.VALVE);
		BlockPos power = new BlockPos(2, 2, 1);
		helper.setBlock(power, Blocks.REDSTONE_BLOCK);
		send(helper, first);
		helper.runAfterDelay(80, () -> {
			ChestBlockEntity target = helper.getBlockEntity(new BlockPos(4, 1, 1), ChestBlockEntity.class);
			helper.assertValueEqual(target.countItem(Items.COBBLESTONE), 0, "nothing passes a closed valve");
			helper.setBlock(power, Blocks.AIR);
			send(helper, first);
			helper.succeedWhen(() -> helper.assertTrue(target.countItem(Items.COBBLESTONE) >= 1, Component.literal("open valve passes items")));
		});
	}

	// --- Frames (ADR-0019) ------------------------------------------------------------------------------------------

	private static FrameMotorBlockEntity motor(GameTestHelper helper) {
		helper.setBlock(MACHINE, AutomationContent.FRAME_MOTOR.block().defaultBlockState()
			.setValue(DirectionalMachineBlock.FACING, Direction.EAST));
		FrameMotorBlockEntity motor = helper.getBlockEntity(MACHINE, FrameMotorBlockEntity.class);
		motor.energy().setStored(FrameMotorBlockEntity.CAPACITY);
		return motor;
	}

	@GameTest(maxTicks = 100)
	public void frameMotorPushesStructure(GameTestHelper helper) {
		FrameMotorBlockEntity motor = motor(helper);
		helper.setBlock(MACHINE.east(1), AutomationContent.MOTION_FRAME);
		helper.setBlock(MACHINE.east(2), AutomationContent.MOTION_FRAME);
		helper.setBlock(MACHINE.east(2).above(), Blocks.STONE);
		helper.setBlock(MACHINE.east(1).south(), Blocks.CHEST);
		helper.getBlockEntity(MACHINE.east(1).south(), ChestBlockEntity.class).setItem(0, new ItemStack(Items.DIAMOND, 3));
		helper.runAfterDelay(2, () -> helper.setBlock(MACHINE.above(), Blocks.REDSTONE_BLOCK));
		helper.succeedWhen(() -> {
			helper.assertBlockPresent(Blocks.AIR, MACHINE.east(1));
			helper.assertBlockPresent(AutomationContent.MOTION_FRAME, MACHINE.east(2));
			helper.assertBlockPresent(AutomationContent.MOTION_FRAME, MACHINE.east(3));
			helper.assertBlockPresent(Blocks.STONE, MACHINE.east(3).above());
			helper.assertBlockPresent(AutomationContent.FRAME_MOTOR.block(), MACHINE);
			ChestBlockEntity chest = helper.getBlockEntity(MACHINE.east(2).south(), ChestBlockEntity.class);
			helper.assertTrue(chest.getItem(0).is(Items.DIAMOND) && chest.getItem(0).getCount() == 3,
				Component.literal("chest moved with its items"));
			helper.assertValueEqual(motor.energy().stored(),
				FrameMotorBlockEntity.CAPACITY - 4 * FrameMotorBlockEntity.COST_PER_BLOCK, "energy used");
		});
	}

	@GameTest(maxTicks = 100)
	public void frameMotorLeavesHalvesBehind(GameTestHelper helper) {
		motor(helper);
		BlockPos frame = MACHINE.east(1);
		helper.setBlock(frame, AutomationContent.MOTION_FRAME);
		helper.setBlock(frame.south(), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.TYPE, ChestType.LEFT));
		helper.setBlock(frame.south().west(), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.TYPE, ChestType.RIGHT));
		helper.setBlock(frame.north().below(), Blocks.STONE);
		helper.setBlock(frame.north(), Blocks.OAK_DOOR);
		helper.setBlock(frame.north().above(), Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
		helper.runAfterDelay(2, () -> helper.setBlock(MACHINE.above(), Blocks.REDSTONE_BLOCK));
		helper.succeedWhen(() -> {
			helper.assertBlockPresent(AutomationContent.MOTION_FRAME, frame.east());
			helper.assertBlockProperty(frame.east().south(), ChestBlock.TYPE, ChestType.SINGLE);
			helper.assertBlockProperty(frame.south().west(), ChestBlock.TYPE, ChestType.SINGLE);
			helper.assertBlockPresent(Blocks.OAK_DOOR, frame.north());
			helper.assertBlockPresent(Blocks.OAK_DOOR, frame.north().above());
		});
	}

	@GameTest(maxTicks = 100)
	public void frameMotorBlockedByBedrock(GameTestHelper helper) {
		FrameMotorBlockEntity motor = motor(helper);
		helper.setBlock(MACHINE.east(1), AutomationContent.MOTION_FRAME);
		helper.setBlock(MACHINE.east(2), Blocks.BEDROCK);
		helper.runAfterDelay(2, () -> helper.setBlock(MACHINE.above(), Blocks.REDSTONE_BLOCK));
		helper.runAfterDelay(15, () -> {
			helper.assertBlockPresent(AutomationContent.MOTION_FRAME, MACHINE.east(1));
			helper.assertBlockPresent(Blocks.BEDROCK, MACHINE.east(2));
			helper.assertValueEqual(motor.energy().stored(), FrameMotorBlockEntity.CAPACITY, "no energy used");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void frameMotorCarriesItselfThroughSideFrames(GameTestHelper helper) {
		motor(helper);
		helper.setBlock(MACHINE.east(1), AutomationContent.MOTION_FRAME);
		helper.setBlock(MACHINE.east(1).south(), AutomationContent.MOTION_FRAME);
		helper.setBlock(MACHINE.south(), AutomationContent.MOTION_FRAME);
		helper.runAfterDelay(2, () -> helper.setBlock(MACHINE.above(), Blocks.REDSTONE_BLOCK));
		helper.succeedWhen(() -> {
			helper.assertBlockPresent(AutomationContent.FRAME_MOTOR.block(), MACHINE.east(1));
			helper.assertBlockPresent(AutomationContent.MOTION_FRAME, MACHINE.east(2));
			helper.assertBlockPresent(AutomationContent.MOTION_FRAME, MACHINE.east(1).south());
			helper.assertBlockPresent(Blocks.AIR, MACHINE);
		});
	}
}

package dev.hemicraft.gametest;

import dev.hemicraft.processing.ProcessingContent;
import dev.hemicraft.energy.monitor.EnergyReading;
import dev.hemicraft.energy.monitor.EnergyMonitorBlockEntity;
import dev.hemicraft.energy.monitor.EnergyHistory;
import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.energy.EnergyContent;
import dev.hemicraft.energy.cable.CableBlock;
import dev.hemicraft.energy.cable.CableType;
import dev.hemicraft.energy.generator.CreativeGeneratorBlockEntity;
import dev.hemicraft.energy.storage.StorageTier;
import dev.hemicraft.machine.DirectionalMachineBlock;
import dev.hemicraft.machine.MachineBlockEntity;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import team.reborn.energy.api.EnergyStorage;
import team.reborn.energy.api.base.SimpleEnergyStorage;

/** Phase 4: energy nets, overvoltage, cable burn, storage and Team Reborn Energy interop. */
public final class EnergyGameTest {
	private static final BlockPos GENERATOR = new BlockPos(1, 1, 1);
	private static final BlockPos STORAGE = new BlockPos(1, 1, 5);

	/** Creative generator at z=1, three cables, a BatBox at z=5 whose output faces away from the cable. */
	private static void line(GameTestHelper helper, EnergyTier tier, CableType cable) {
		helper.setBlock(GENERATOR, EnergyContent.CREATIVE_GENERATOR.block());
		for (int z = 2; z <= 4; z++) {
			helper.setBlock(new BlockPos(1, 1, z), EnergyContent.CABLES.get(cable));
		}
		helper.setBlock(STORAGE, EnergyContent.STORAGE.get(StorageTier.BATBOX).block().defaultBlockState()
			.setValue(DirectionalMachineBlock.FACING, Direction.SOUTH));
		CreativeGeneratorBlockEntity generator = helper.getBlockEntity(GENERATOR, CreativeGeneratorBlockEntity.class);
		generator.setTier(tier);
	}

	private static long stored(GameTestHelper helper, BlockPos pos) {
		return helper.getBlockEntity(pos, MachineBlockEntity.class).energy().stored();
	}

	@GameTest(maxTicks = 200)
	public void generatorChargesStorageThroughCable(GameTestHelper helper) {
		line(helper, EnergyTier.LV, CableType.TIN);
		helper.succeedWhen(() -> {
			long stored = stored(helper, STORAGE);
			helper.assertTrue(stored >= 1000, Component.literal("BatBox should have received 1000 EU, has " + stored));
		});
	}

	/** ADR-0069: a detector cable in the line lights while energy passes it. */
	@GameTest(maxTicks = 100)
	public void detectorCableSignals(GameTestHelper helper) {
		line(helper, EnergyTier.LV, CableType.TIN);
		BlockPos detector = new BlockPos(1, 1, 3);
		helper.setBlock(detector, EnergyContent.DETECTOR_CABLE);
		helper.succeedWhen(() -> {
			helper.assertTrue(helper.getBlockState(detector).getValue(dev.hemicraft.energy.cable.SwitchedCableBlock.POWERED),
				Component.literal("detector cable should be powered"));
			helper.assertTrue(stored(helper, STORAGE) > 0, Component.literal("energy passes"));
		});
	}

	/** ADR-0069: a splitter cable with a redstone block next to it cuts the line. */
	@GameTest(maxTicks = 100)
	public void splitterCableCuts(GameTestHelper helper) {
		line(helper, EnergyTier.LV, CableType.TIN);
		BlockPos splitter = new BlockPos(1, 1, 3);
		helper.setBlock(splitter, EnergyContent.SPLITTER_CABLE);
		helper.setBlock(splitter.east(), net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK);
		helper.runAfterDelay(40, () -> {
			helper.assertValueEqual(stored(helper, STORAGE), 0L, "energy behind an open splitter");
			helper.setBlock(splitter.east(), net.minecraft.world.level.block.Blocks.AIR);
			helper.succeedWhen(() -> helper.assertTrue(stored(helper, STORAGE) > 0, Component.literal("closed again, energy passes")));
		});
	}

	/** ADR-0069: the charge pad charges a battery the player carries. */
	@GameTest
	public void chargePadCharges(GameTestHelper helper) {
		helper.setBlock(GENERATOR, EnergyContent.CHARGE_PAD);
		dev.hemicraft.energy.pad.ChargePadBlockEntity pad = helper.getBlockEntity(GENERATOR, dev.hemicraft.energy.pad.ChargePadBlockEntity.class);
		pad.energy().setStored(10_000);
		net.minecraft.world.entity.player.Player player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
		player.getInventory().setItem(3, new net.minecraft.world.item.ItemStack(EnergyContent.RE_BATTERY));
		// an RE-Battery takes low voltage, 32 EU a tick
		helper.assertValueEqual(pad.charge(player), 32L, "EU given in one tick");
		helper.assertValueEqual(EnergyContent.RE_BATTERY.getStoredEnergy(player.getInventory().getItem(3)), 32L, "EU in the battery");
		helper.succeed();
	}

	/** Behind the BatBox begins another net, but the monitor sees both. */
	@GameTest(maxTicks = 100)
	public void monitorSeesTheWholeGrid(GameTestHelper helper) {
		line(helper, EnergyTier.LV, CableType.TIN);
		BlockPos behind = STORAGE.south();
		helper.setBlock(behind, EnergyContent.CABLES.get(CableType.TIN));
		helper.setBlock(behind.south(), ProcessingContent.macerator().block());
		helper.setBlock(behind.west(), EnergyContent.ENERGY_MONITOR);
		helper.runAfterDelay(45, () -> {
			EnergyReading reading = helper.getBlockEntity(behind.west(), EnergyMonitorBlockEntity.class).reading(0);
			helper.assertTrue(reading.connected(), Component.literal("not connected"));
			helper.assertValueEqual(reading.capacity(), StorageTier.BATBOX.capacity(), "capacity");
			helper.assertTrue(reading.stored() > 0, Component.literal("nothing stored"));
			helper.assertValueEqual(reading.seconds()[EnergyHistory.SERIES], 320, "production in tenths of EU/t");
			helper.assertTrue(reading.seconds()[1] > 0, Component.literal("the macerator takes energy"));
			helper.succeed();
		});
	}

	@GameTest
	public void machinesRefuseOvervoltage(GameTestHelper helper) {
		line(helper, EnergyTier.MV, CableType.INSULATED_COPPER);
		helper.runAfterDelay(15, () -> {
			MachineBlockEntity storage = helper.getBlockEntity(STORAGE, MachineBlockEntity.class);
			helper.assertTrue(storage.overvoltage(), Component.literal("the BatBox should complain"));
			helper.assertValueEqual(storage.energy().stored(), 0L, "energy of the BatBox");
			helper.succeed();
		});
	}

	@GameTest
	public void overloadedCableBurns(GameTestHelper helper) {
		line(helper, EnergyTier.MV, CableType.TIN);
		Block tin = EnergyContent.CABLES.get(CableType.TIN);
		helper.succeedWhen(() -> {
			boolean anyBurnt = false;
			for (int z = 2; z <= 4; z++) {
				anyBurnt |= !helper.getBlockState(new BlockPos(1, 1, z)).is(tin);
			}
			helper.assertTrue(anyBurnt, Component.literal("a tin cable should burn under a 128 EU/t packet"));
			helper.assertBlockPresent(EnergyContent.STORAGE.get(StorageTier.BATBOX).block(), STORAGE);
		});
	}

	@GameTest(maxTicks = 200)
	public void cutCableStopsFlow(GameTestHelper helper) {
		line(helper, EnergyTier.LV, CableType.TIN);
		long[] before = new long[1];
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(stored(helper, STORAGE) > 0, Component.literal("no energy before the cut")))
			.thenExecute(() -> helper.destroyBlock(new BlockPos(1, 1, 3)))
			.thenExecuteAfter(5, () -> before[0] = stored(helper, STORAGE))
			.thenExecuteAfter(20, () -> helper.assertValueEqual(stored(helper, STORAGE), before[0], "BatBox charge after the cable was cut"))
			.thenSucceed();
	}

	@GameTest
	public void cablesConnectToMachines(GameTestHelper helper) {
		line(helper, EnergyTier.LV, CableType.TIN);
		helper.assertBlockState(new BlockPos(1, 1, 2), state -> state.getValue(CableBlock.NORTH) && state.getValue(CableBlock.SOUTH),
			state -> Component.literal("cable next to the generator should connect both ways, was " + state));
		helper.succeed();
	}

	@GameTest(maxTicks = 200)
	public void teamRebornEnergyInterop(GameTestHelper helper) {
		BlockPos pos = new BlockPos(1, 1, 1);
		helper.setBlock(pos, EnergyContent.STORAGE.get(StorageTier.BATBOX).block().defaultBlockState()
			.setValue(DirectionalMachineBlock.FACING, Direction.UP));
		BlockPos absolute = helper.absolutePos(pos);
		EnergyStorage input = EnergyStorage.SIDED.find(helper.getLevel(), absolute, Direction.NORTH);
		EnergyStorage output = EnergyStorage.SIDED.find(helper.getLevel(), absolute, Direction.UP);
		helper.assertTrue(input != null && output != null, Component.literal("BatBox should expose TR energy storage"));
		try (Transaction tx = Transaction.openOuter()) {
			helper.assertValueEqual(input.insert(1000, tx), 1000L, "TR insert into the BatBox");
			helper.assertValueEqual(output.insert(1000, tx), 0L, "the output face accepts nothing");
			tx.commit();
		}
		helper.assertValueEqual(stored(helper, pos), 1000L, "stored after TR insert");

		// A battery in the charge slot takes energy from the buffer.
		MachineBlockEntity box = helper.getBlockEntity(pos, MachineBlockEntity.class);
		box.setItem(0, new ItemStack(EnergyContent.RE_BATTERY));
		helper.succeedWhen(() -> {
			long charge = EnergyContent.RE_BATTERY.getStoredEnergy(box.getItem(0));
			helper.assertValueEqual(charge, 1000L, "battery charge");
		});
	}

	/** Stands for a generator of another mod: a conduit that only gives energy. */
	private static final SimpleEnergyStorage FOREIGN = new SimpleEnergyStorage(5000, 0, 100);

	static {
		EnergyStorage.SIDED.registerForBlocks((level, pos, state, entity, side) -> FOREIGN, Blocks.CONDUIT);
	}

	@GameTest(maxTicks = 200)
	public void foreignGeneratorFeedsCables(GameTestHelper helper) {
		FOREIGN.amount = 1000;
		line(helper, EnergyTier.LV, CableType.TIN);
		helper.setBlock(GENERATOR, Blocks.CONDUIT);
		long before = stored(helper, STORAGE);
		helper.succeedWhen(() -> {
			helper.assertValueEqual(FOREIGN.amount, 0L, "energy left in the foreign generator");
			long gained = stored(helper, STORAGE) - before;
			helper.assertTrue(gained > 800 && gained <= 1000, Component.literal("BatBox gained " + gained));
		});
	}
}

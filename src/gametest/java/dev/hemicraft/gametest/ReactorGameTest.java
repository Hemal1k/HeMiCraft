package dev.hemicraft.gametest;

import dev.hemicraft.core.config.CommonConfig;
import dev.hemicraft.energy.EnergyContent;
import dev.hemicraft.energy.cable.CableType;
import dev.hemicraft.energy.storage.StorageTier;
import dev.hemicraft.machine.DirectionalMachineBlock;
import dev.hemicraft.machine.MachineBlockEntity;
import dev.hemicraft.nuclear.NuclearContent;
import dev.hemicraft.nuclear.ReactorBlockEntity;
import dev.hemicraft.nuclear.ReactorComponent;
import dev.hemicraft.nuclear.ReactorComponentItem;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/** Phase 9 nuclear reactor in the world (ADR-0023); the simulation itself is covered by ReactorSimTest. */
public final class ReactorGameTest {
	private static final BlockPos REACTOR = new BlockPos(1, 1, 1);

	private static ReactorBlockEntity reactor(GameTestHelper helper, boolean powered) {
		helper.setBlock(REACTOR, NuclearContent.NUCLEAR_REACTOR.block());
		if (powered) {
			helper.setBlock(REACTOR.west(), Blocks.REDSTONE_BLOCK);
		}
		return helper.getBlockEntity(REACTOR, ReactorBlockEntity.class);
	}

	@GameTest
	public void signalRunsTheReactor(GameTestHelper helper) {
		ReactorBlockEntity reactor = reactor(helper, true);
		reactor.setItem(0, new ItemStack(NuclearContent.QUAD_URANIUM_FUEL_ROD));
		reactor.reactorSecond(helper.getLevel());
		helper.assertValueEqual(reactor.euPerTick(), 60.0, "EU/t of a lone quad rod");
		helper.assertValueEqual(reactor.hullHeat(), 96, "hull heat after one second");
		helper.assertValueEqual(ReactorComponentItem.value(reactor.getItem(0)), 1, "rod seconds used");
		helper.assertTrue(reactor.comparatorLevel() > 0, "comparator reads the hull heat");
		helper.succeedWhen(() -> helper.assertTrue(reactor.energy().stored() > 0, "energy buffered"));
	}

	@GameTest
	public void noSignalNoReaction(GameTestHelper helper) {
		ReactorBlockEntity reactor = reactor(helper, false);
		reactor.setItem(0, new ItemStack(NuclearContent.QUAD_URANIUM_FUEL_ROD));
		reactor.reactorSecond(helper.getLevel());
		helper.assertValueEqual(reactor.euPerTick(), 0.0, "EU/t without a signal");
		helper.assertValueEqual(reactor.hullHeat(), 0, "hull heat without a signal");
		helper.succeed();
	}

	@GameTest
	public void chambersAddColumns(GameTestHelper helper) {
		ReactorBlockEntity reactor = reactor(helper, false);
		helper.assertValueEqual(reactor.columns(), 3, "bare reactor");
		helper.assertFalse(reactor.canPlaceItem(3, new ItemStack(NuclearContent.HEAT_VENT)), "column 4 locked");
		helper.setBlock(REACTOR.north(), NuclearContent.REACTOR_CHAMBER);
		helper.setBlock(REACTOR.above(), NuclearContent.REACTOR_CHAMBER);
		helper.assertValueEqual(reactor.columns(), 5, "two chambers");
		helper.assertTrue(reactor.canPlaceItem(4, new ItemStack(NuclearContent.HEAT_VENT)), "column 5 open");
		helper.assertFalse(reactor.canPlaceItem(0, new ItemStack(Blocks.DIRT)), "only reactor components");
		helper.succeed();
	}

	/** A reactor closed in by six chambers still gets its signal, and its energy leaves through them. */
	@GameTest(maxTicks = 200)
	public void fullReactorWorksThroughChambers(GameTestHelper helper) {
		BlockPos center = new BlockPos(3, 2, 3);
		helper.setBlock(center, NuclearContent.NUCLEAR_REACTOR.block());
		for (Direction side : Direction.values()) {
			helper.setBlock(center.relative(side), NuclearContent.REACTOR_CHAMBER);
		}
		ReactorBlockEntity reactor = helper.getBlockEntity(center, ReactorBlockEntity.class);
		helper.assertValueEqual(reactor.columns(), 9, "six chambers");
		reactor.setItem(0, new ItemStack(NuclearContent.URANIUM_FUEL_ROD));
		helper.setBlock(center.west(2), Blocks.REDSTONE_BLOCK);
		BlockPos cable = center.east(2);
		helper.setBlock(cable, EnergyContent.CABLES.get(CableType.INSULATED_COPPER));
		BlockPos storage = cable.east();
		helper.setBlock(storage, EnergyContent.STORAGE.get(StorageTier.BATBOX).block().defaultBlockState()
			.setValue(DirectionalMachineBlock.FACING, Direction.EAST));
		helper.succeedWhen(() -> helper.assertTrue(helper.getBlockEntity(storage, MachineBlockEntity.class).energy().stored() > 0,
			"energy should leave through a chamber"));
	}

	@GameTest
	public void spentRodBecomesDepleted(GameTestHelper helper) {
		ReactorBlockEntity reactor = reactor(helper, true);
		ItemStack rod = new ItemStack(NuclearContent.URANIUM_FUEL_ROD);
		ReactorComponentItem.setValue(rod, ReactorComponent.URANIUM_ROD.max - 1);
		reactor.setItem(0, rod);
		reactor.reactorSecond(helper.getLevel());
		helper.assertTrue(reactor.getItem(0).is(NuclearContent.DEPLETED_URANIUM_FUEL_ROD), "depleted rod in the slot");
		helper.succeed();
	}

	@GameTest
	public void ventKeepsHullCool(GameTestHelper helper) {
		ReactorBlockEntity reactor = reactor(helper, true);
		reactor.setItem(0, new ItemStack(NuclearContent.URANIUM_FUEL_ROD));
		reactor.setItem(1, new ItemStack(NuclearContent.HEAT_VENT));
		for (int i = 0; i < 10; i++) {
			reactor.reactorSecond(helper.getLevel());
		}
		helper.assertValueEqual(reactor.hullHeat(), 0, "hull heat with a vent");
		helper.assertTrue(reactor.getItem(1).is(NuclearContent.HEAT_VENT), "vent survives");
		helper.succeed();
	}

	@GameTest
	public void meltdownDestroysReactor(GameTestHelper helper) {
		CommonConfig.Nuclear config = CommonConfig.get().nuclear;
		boolean explosions = config.reactorExplosions;
		config.reactorExplosions = false;
		try {
			ReactorBlockEntity reactor = reactor(helper, true);
			reactor.setItem(0, new ItemStack(NuclearContent.QUAD_URANIUM_FUEL_ROD));
			reactor.setHullHeat(9_950);
			reactor.reactorSecond(helper.getLevel());
			helper.assertBlockPresent(Blocks.AIR, REACTOR);
		} finally {
			config.reactorExplosions = explosions;
		}
		helper.succeed();
	}
}

package dev.hemicraft.nuclear;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

final class ReactorSimTest {
	private static int slot(int row, int column) {
		return row * ReactorSim.MAX_COLUMNS + column;
	}

	private static ReactorSim sim(int columns) {
		ReactorSim sim = new ReactorSim();
		sim.setColumns(columns);
		return sim;
	}

	@Test
	void singleDualAndQuadRodsMatchIc2() {
		ReactorComponent[] rods = {ReactorComponent.URANIUM_ROD, ReactorComponent.DUAL_URANIUM_ROD, ReactorComponent.QUAD_URANIUM_ROD};
		double[] eu = {5, 20, 60};
		int[] heat = {4, 24, 96};
		for (int i = 0; i < rods.length; i++) {
			ReactorSim sim = sim(3);
			sim.set(slot(2, 1), rods[i], 0);
			ReactorSim.Result result = sim.tick(true);
			assertEquals(eu[i], result.euPerTick(), 1e-9, rods[i].name());
			assertEquals(heat[i], sim.hullHeat(), rods[i].name());
			assertEquals(1, sim.value(slot(2, 1)), "one second used");
		}
	}

	@Test
	void neighbouringRodsPulseEachOther() {
		ReactorSim sim = sim(3);
		sim.set(slot(0, 0), ReactorComponent.URANIUM_ROD, 0);
		sim.set(slot(0, 1), ReactorComponent.URANIUM_ROD, 0);
		ReactorSim.Result result = sim.tick(true);
		assertEquals(20, result.euPerTick(), 1e-9);
		assertEquals(24, sim.hullHeat());
	}

	@Test
	void reflectorAddsPulseAndWears() {
		ReactorSim sim = sim(3);
		sim.set(slot(0, 0), ReactorComponent.DUAL_URANIUM_ROD, 0);
		sim.set(slot(0, 1), ReactorComponent.NEUTRON_REFLECTOR, 0);
		ReactorSim.Result result = sim.tick(true);
		assertEquals(2 * 3 * 5, result.euPerTick(), 1e-9);
		assertEquals(2, sim.value(slot(0, 1)), "one wear per rod");
	}

	@Test
	void wornReflectorBreaks() {
		ReactorSim sim = sim(3);
		sim.set(slot(0, 0), ReactorComponent.URANIUM_ROD, 0);
		sim.set(slot(0, 1), ReactorComponent.NEUTRON_REFLECTOR, ReactorComponent.NEUTRON_REFLECTOR.max - 1);
		sim.tick(true);
		assertNull(sim.part(slot(0, 1)));
	}

	@Test
	void iridiumReflectorNeverBreaks() {
		ReactorSim sim = sim(3);
		sim.set(slot(0, 0), ReactorComponent.QUAD_URANIUM_ROD, 0);
		sim.set(slot(0, 1), ReactorComponent.IRIDIUM_NEUTRON_REFLECTOR, 1_000_000);
		sim.tick(true);
		assertEquals(ReactorComponent.IRIDIUM_NEUTRON_REFLECTOR, sim.part(slot(0, 1)));
	}

	@Test
	void heatGoesToNeighbourVentNotHull() {
		ReactorSim sim = sim(3);
		sim.set(slot(0, 0), ReactorComponent.URANIUM_ROD, 0);
		sim.set(slot(0, 1), ReactorComponent.HEAT_VENT, 0);
		sim.tick(true);
		assertEquals(0, sim.hullHeat());
		assertEquals(0, sim.value(slot(0, 1)), "4 hU in, 6 hU vented");
	}

	@Test
	void heatSplitsBetweenNeighbours() {
		ReactorSim sim = sim(3);
		sim.set(slot(1, 1), ReactorComponent.QUAD_URANIUM_ROD, 0);
		sim.set(slot(0, 1), ReactorComponent.COOLANT_CELL_10K, 0);
		sim.set(slot(2, 1), ReactorComponent.COOLANT_CELL_10K, 0);
		sim.tick(true);
		assertEquals(48, sim.value(slot(0, 1)));
		assertEquals(48, sim.value(slot(2, 1)));
		assertEquals(0, sim.hullHeat());
	}

	@Test
	void overheatedComponentMelts() {
		ReactorSim sim = sim(3);
		sim.set(slot(0, 0), ReactorComponent.QUAD_URANIUM_ROD, 0);
		sim.set(slot(0, 1), ReactorComponent.HEAT_VENT, 990);
		sim.tick(true);
		assertNull(sim.part(slot(0, 1)));
	}

	@Test
	void reactorVentPullsFromHull() {
		ReactorSim sim = sim(3);
		sim.setHullHeat(100);
		sim.set(slot(0, 0), ReactorComponent.OVERCLOCKED_HEAT_VENT, 0);
		sim.tick(false);
		assertEquals(64, sim.hullHeat());
		assertEquals(16, sim.value(slot(0, 0)), "36 pulled, 20 vented");
	}

	@Test
	void componentVentCoolsNeighbours() {
		ReactorSim sim = sim(3);
		sim.set(slot(0, 0), ReactorComponent.COOLANT_CELL_10K, 10);
		sim.set(slot(0, 1), ReactorComponent.COMPONENT_HEAT_VENT, 0);
		sim.set(slot(0, 2), ReactorComponent.COOLANT_CELL_10K, 3);
		sim.tick(false);
		assertEquals(6, sim.value(slot(0, 0)));
		assertEquals(0, sim.value(slot(0, 2)));
	}

	@Test
	void exchangerEqualisesWithHull() {
		ReactorSim sim = sim(3);
		sim.setHullHeat(5_000);
		sim.set(slot(0, 0), ReactorComponent.REACTOR_HEAT_EXCHANGER, 0);
		sim.tick(false);
		assertEquals(5_000 - 72, sim.hullHeat());
		assertEquals(72, sim.value(slot(0, 0)));
		assertEquals(0, ReactorSim.balance(500, 1_000, 5_000, 10_000, 100), "equal fill moves nothing");
		assertEquals(-50, ReactorSim.balance(0, 1_000, 5_000, 10_000, 50), "pulls from the fuller side");
	}

	@Test
	void rodDepletesAfterItsLifetime() {
		ReactorSim sim = sim(3);
		sim.set(slot(0, 0), ReactorComponent.MOX_ROD, ReactorComponent.MOX_ROD.max - 1);
		sim.tick(true);
		assertEquals(ReactorComponent.DEPLETED_MOX_ROD, sim.part(slot(0, 0)));
		ReactorSim.Result next = sim.tick(true);
		assertEquals(0, next.euPerTick(), 1e-9, "depleted rods make nothing");
	}

	@Test
	void moxGainsWithHullHeat() {
		ReactorSim sim = sim(3);
		sim.set(slot(0, 0), ReactorComponent.MOX_ROD, 0);
		sim.setHullHeat(5_000);
		assertEquals(15, sim.tick(true).euPerTick(), 1e-9);
	}

	@Test
	void stoppedReactorMakesNothing() {
		ReactorSim sim = sim(3);
		sim.set(slot(0, 0), ReactorComponent.QUAD_URANIUM_ROD, 0);
		ReactorSim.Result result = sim.tick(false);
		assertEquals(0, result.euPerTick(), 1e-9);
		assertEquals(0, sim.hullHeat());
		assertEquals(0, sim.value(slot(0, 0)));
	}

	@Test
	void columnsOutsideTheReactorAreIgnored() {
		ReactorSim sim = sim(3);
		sim.set(slot(0, 3), ReactorComponent.QUAD_URANIUM_ROD, 0);
		sim.set(slot(0, 2), ReactorComponent.QUAD_URANIUM_ROD, 0);
		assertEquals(60, sim.tick(true).euPerTick(), 1e-9, "only the rod in column 2 runs, alone");
		sim.setColumns(4);
		assertEquals(2 * 4 * 4 * 5, sim.tick(true).euPerTick(), 1e-9, "with a chamber both run and pulse each other");
	}

	@Test
	void platingRaisesHullAndMeltdownAtCapacity() {
		ReactorSim sim = sim(3);
		sim.set(slot(5, 0), ReactorComponent.REACTOR_PLATING, 0);
		assertEquals(11_000, sim.maxHullHeat());
		sim.set(slot(0, 0), ReactorComponent.QUAD_URANIUM_ROD, 0);
		sim.setHullHeat(10_950);
		assertTrue(sim.tick(true).meltdown());
		ReactorSim cold = sim(3);
		cold.set(slot(0, 0), ReactorComponent.URANIUM_ROD, 0);
		assertFalse(cold.tick(true).meltdown());
		assertTrue(cold.explosionPower() > 0);
	}
}

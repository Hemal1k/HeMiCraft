package dev.hemicraft.balance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.hemicraft.energy.generator.GeneratorBlockEntity;
import dev.hemicraft.energy.generator.GeothermalGeneratorBlockEntity;
import dev.hemicraft.logistics.oil.OilContent;
import dev.hemicraft.logistics.quarry.Drill;
import dev.hemicraft.processing.ElectricFurnaceBlockEntity;
import dev.hemicraft.processing.RecipeMachineBlockEntity;
import org.junit.jupiter.api.Test;

/** The balance anchors of docs/design/progression.md and ADR-0031, checked on the real constants. */
class BalanceAnchorsTest {
	private static final int COAL_FURNACE_TICKS = 1600;

	@Test
	void coalIsWorth4000Eu() {
		assertEquals(4000, COAL_FURNACE_TICKS / 4 * GeneratorBlockEntity.EU_PER_TICK);
	}

	@Test
	void firstGeneratorRunsFiveMacerators() {
		assertEquals(5, GeneratorBlockEntity.EU_PER_TICK / RecipeMachineBlockEntity.EU_PER_TICK);
	}

	@Test
	void lavaIsWorthTheSameInBothGenerators() {
		assertEquals(GeothermalGeneratorBlockEntity.EU_PER_BUCKET,
			(long) GeneratorBlockEntity.LAVA_BURN_TICKS * GeneratorBlockEntity.EU_PER_TICK);
	}

	@Test
	void electricSmeltingBeatsBurningCoalInAFurnace() {
		long euPerSmelt = ElectricFurnaceBlockEntity.TIME * ElectricFurnaceBlockEntity.EU_PER_TICK;
		assertTrue(4000 / euPerSmelt > 8, "one coal through a generator should smelt more than the 8 items of a furnace");
	}

	@Test
	void refiningPaysOff() {
		long oil = OilContent.OIL_MILLI_EU * OilContent.OIL_TICKS / 1000;
		long fuel = OilContent.FUEL_MILLI_EU * OilContent.FUEL_TICKS / 1000;
		assertTrue(fuel > 2 * oil && oil > GeothermalGeneratorBlockEntity.EU_PER_BUCKET, "fuel > 2× oil > lava per bucket");
	}

	@Test
	void quarryStoneCostNeedsMv() {
		long stone = Drill.BASE_COST + (long) Math.ceil(Drill.COST_PER_HARDNESS * 1.5);
		assertTrue(stone >= 100 && stone <= 200, "a stone block costs " + stone + " EU");
	}
}

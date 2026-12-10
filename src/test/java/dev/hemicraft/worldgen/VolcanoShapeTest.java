package dev.hemicraft.worldgen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VolcanoShapeTest {
	private static final int GROUND = 70;

	private static VolcanoShape shape(VolcanoKind kind, long seed) {
		return new VolcanoShape(kind, seed, kind.maxRadius, kind.maxHeight, GROUND);
	}

	/** A structure may only reach 8 chunks from the chunk it starts in. */
	@Test
	void staysWithinEightChunks() {
		for (VolcanoKind kind : VolcanoKind.values()) {
			assertTrue(shape(kind, 1).reach() <= 8 * 16 + 7, kind + " reaches " + shape(kind, 1).reach());
		}
	}

	@Test
	void towersAboveTheGround() {
		for (VolcanoKind kind : VolcanoKind.values()) {
			for (long seed = 0; seed < 5; seed++) {
				VolcanoShape shape = shape(kind, seed);
				int peak = 0;
				for (int dx = -shape.reach(); dx <= shape.reach(); dx++) {
					for (int dz = -shape.reach(); dz <= shape.reach(); dz++) {
						int top = shape.top(dx, dz, GROUND);
						assertTrue(top >= GROUND, kind + " never digs below the ground");
						peak = Math.max(peak, top);
					}
				}
				assertTrue(peak >= GROUND + kind.maxHeight * 0.9 && peak <= GROUND + kind.maxHeight + 14, kind + " peak at " + peak);
				assertEquals(GROUND, shape.top(shape.reach(), 0, GROUND), "flat ground beyond the foot");
			}
		}
	}

	/** Around the crater only the streams are as low as the lake. */
	@Test
	void rimHoldsTheLake() {
		for (VolcanoKind kind : VolcanoKind.values()) {
			for (long seed = 0; seed < 20; seed++) {
				VolcanoShape shape = shape(kind, seed);
				int r = (int) Math.ceil(shape.craterRadius) + 1;
				for (int dx = -r; dx <= r; dx++) {
					for (int dz = -r; dz <= r; dz++) {
						boolean edge = !shape.inCrater(dx, dz) && (shape.inCrater(dx + 1, dz) || shape.inCrater(dx - 1, dz)
							|| shape.inCrater(dx, dz + 1) || shape.inCrater(dx, dz - 1));
						if (edge && !shape.stream(dx, dz)) {
							assertTrue(shape.top(dx, dz, GROUND) > shape.lakeY, kind + " rim gap at " + dx + "," + dz + " seed " + seed);
						}
					}
				}
			}
		}
	}

	/** Gem pockets are closed: there is rock above them. */
	@Test
	void pocketsAreInsideTheMountain() {
		for (VolcanoKind kind : VolcanoKind.values()) {
			for (long seed = 0; seed < 20; seed++) {
				VolcanoShape shape = shape(kind, seed);
				for (VolcanoShape.Pocket pocket : shape.pockets()) {
					assertTrue(shape.top(pocket.x(), pocket.z(), GROUND) > GROUND + pocket.y() + pocket.radius() - 4, kind + " " + pocket);
				}
			}
		}
	}
}

package dev.hemicraft;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Placeholder unit test; pure-logic tests (energy graph, reactor simulation) will live here. */
final class SanityTest {
	@Test
	void modIdIsStable() {
		assertEquals("hemicraft", HeMiCraft.MOD_ID);
	}
}

package dev.hemicraft.redstone;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.hemicraft.redstone.wire.WireNet;
import org.junit.jupiter.api.Test;

class WireNetTest {
	/** A straight line of {@code n} nodes. */
	private static int[][] line(int n) {
		int[][] adjacency = new int[n][];
		for (int i = 0; i < n; i++) {
			if (n == 1) {
				adjacency[i] = new int[0];
			} else if (i == 0) {
				adjacency[i] = new int[] {1};
			} else if (i == n - 1) {
				adjacency[i] = new int[] {i - 1};
			} else {
				adjacency[i] = new int[] {i - 1, i + 1};
			}
		}
		return adjacency;
	}

	@Test
	void signalDecaysOnePerSegment() {
		int[] input = new int[4];
		input[0] = 255;
		assertArrayEquals(new int[] {255, 254, 253, 252}, WireNet.solve(line(4), input));
	}

	@Test
	void strongestInputWins() {
		int[] input = {0, 0, 0, 0, 255};
		input[0] = 100;
		assertArrayEquals(new int[] {251, 252, 253, 254, 255}, WireNet.solve(line(5), input));
	}

	@Test
	void signalDiesOutAfterMaxSegments() {
		int n = 300;
		int[] input = new int[n];
		input[0] = 255;
		int[] strength = WireNet.solve(line(n), input);
		assertEquals(1, strength[254]);
		assertEquals(0, strength[255]);
		assertEquals(0, strength[299]);
	}

	@Test
	void loopsDoNotSustainThemselves() {
		int[][] ring = {{1, 3}, {0, 2}, {1, 3}, {2, 0}};
		assertArrayEquals(new int[4], WireNet.solve(ring, new int[4]));
	}

	@Test
	void ringTakesShortestPath() {
		int[][] ring = {{1, 3}, {0, 2}, {1, 3}, {2, 0}};
		assertArrayEquals(new int[] {255, 254, 253, 254}, WireNet.solve(ring, new int[] {255, 0, 0, 0}));
	}

	@Test
	void vanillaConversionIsDigital() {
		assertEquals(0, WireNet.fromVanilla(0));
		assertEquals(255, WireNet.fromVanilla(1));
		assertEquals(15, WireNet.toVanilla(1));
		assertEquals(0, WireNet.toVanilla(0));
	}
}

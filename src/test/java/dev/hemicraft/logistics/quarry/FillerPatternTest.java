package dev.hemicraft.logistics.quarry;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.hemicraft.logistics.quarry.FillerPattern.Action;
import org.junit.jupiter.api.Test;

final class FillerPatternTest {
	/** Counts the cells of a 5 x 3 x 5 box (0..4, 0..2, 0..4) that get {@code wanted}. */
	private static int count(FillerPattern pattern, Action wanted) {
		int n = 0;
		for (int x = 0; x <= 4; x++) {
			for (int y = 0; y <= 2; y++) {
				for (int z = 0; z <= 4; z++) {
					if (pattern.action(x, y, z, 0, 0, 0, 4, 2, 4) == wanted) {
						n++;
					}
				}
			}
		}
		return n;
	}

	@Test
	void fillAndClearTouchEveryCell() {
		assertEquals(75, count(FillerPattern.FILL, Action.PLACE));
		assertEquals(75, count(FillerPattern.CLEAR, Action.REMOVE));
	}

	@Test
	void boxIsTheShell() {
		assertEquals(75 - 3 * 1 * 3, count(FillerPattern.BOX, Action.PLACE));
	}

	@Test
	void frameIsTheTwelveEdges() {
		// 4 vertical edges of 3 + 8 horizontal edges of 5, minus the 8 corners counted twice.
		assertEquals(4 * 3 + 8 * 5 - 8 * 2, count(FillerPattern.FRAME, Action.PLACE));
	}

	@Test
	void pyramidShrinksPerLayer() {
		assertEquals(25 + 9 + 1, count(FillerPattern.PYRAMID, Action.PLACE));
	}

	@Test
	void flattenFillsTheFloorAndClearsAbove() {
		assertEquals(25, count(FillerPattern.FLATTEN, Action.PLACE));
		assertEquals(50, count(FillerPattern.FLATTEN, Action.REMOVE));
	}

	@Test
	void patternsCycle() {
		assertEquals(FillerPattern.CLEAR, FillerPattern.FILL.next());
		assertEquals(FillerPattern.FILL, FillerPattern.FLATTEN.next());
		assertEquals(FillerPattern.FLATTEN, FillerPattern.of(99));
	}
}

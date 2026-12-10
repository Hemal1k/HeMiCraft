package dev.hemicraft.energy.monitor;

import java.util.Arrays;

/** The last values of production, consumption (tenths of EU/t) and stored energy (thousandths), oldest first. */
public final class EnergyHistory {
	public static final int LENGTH = 120;
	public static final int SERIES = 3;

	private int[] values = new int[0];
	private long added;

	void add(int produced, int consumed, int stored) {
		int from = values.length == LENGTH * SERIES ? SERIES : 0;
		int[] next = Arrays.copyOfRange(values, from, values.length + SERIES);
		next[next.length - 3] = produced;
		next[next.length - 2] = consumed;
		next[next.length - 1] = stored;
		values = next;
		added++;
	}

	long added() {
		return added;
	}

	/** Average of the newest {@code count} values. */
	int average(int series, int count) {
		long sum = 0;
		int size = values.length / SERIES;
		for (int i = size - count; i < size; i++) {
			sum += values[i * SERIES + series];
		}
		return (int) (sum / count);
	}

	/** {@link #SERIES} numbers for every moment. */
	int[] values() {
		return values;
	}

	void load(int[] saved) {
		if (saved.length % SERIES == 0 && saved.length <= LENGTH * SERIES) {
			values = saved;
		}
	}
}

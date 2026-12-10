package dev.hemicraft.worldgen;

/**
 * The shape of one volcano (ADR-0036): the mountain with ridges and side cones, its crater, the streams of lava that leave
 * the crater through notches in the rim, and the gem pockets inside. Pure maths on the position relative to the axis, so
 * every chunk of the structure computes the same mountain.
 */
public final class VolcanoShape {
	/** The foot may reach this much further than {@link #radius}. */
	private static final double MAX_STRETCH = 1.2;
	private static final int SIDE_CONES = 3;

	/** A hollow lined with crystals; positions are relative to the axis and to {@link #baseY}. */
	public record Pocket(int x, int y, int z, int radius, int gem) {
	}

	public final VolcanoKind kind;
	public final long seed;
	public final int radius;
	public final int height;
	public final double craterRadius;
	/** Ground level at the axis. */
	public final int baseY;
	/** Surface of the lake in the crater (the crater floor of a dead volcano). */
	public final int lakeY;
	private final int lakeDepth;
	private final double[] streamAngles;
	private final double[] streamLengths;
	private final double[][] sideCones = new double[SIDE_CONES][];
	private final Pocket[] pockets;

	public VolcanoShape(VolcanoKind kind, long seed, int radius, int height, int baseY) {
		this.kind = kind;
		this.seed = seed;
		this.radius = radius;
		this.height = height;
		this.baseY = baseY;
		this.craterRadius = radius * kind.crater;
		this.lakeY = baseY + height - (int) (height * kind.lakeDrop);
		this.lakeDepth = kind == VolcanoKind.CALDERA ? 14 : 6;
		int streams = kind.streams == 0 ? 0 : kind.streams - (int) (random(1, 0, 0) * 2);
		this.streamAngles = new double[streams];
		this.streamLengths = new double[streams];
		for (int i = 0; i < streams; i++) {
			streamAngles[i] = 2 * Math.PI * (i + random(2, i, 0) * 0.6) / streams;
			streamLengths[i] = 0.45 + 0.45 * random(3, i, 0);
		}
		for (int i = 0; i < SIDE_CONES; i++) {
			double angle = 2 * Math.PI * (i + random(8, i, 0)) / SIDE_CONES;
			double distance = radius * (0.62 + 0.2 * random(9, i, 0));
			double size = radius * (0.12 + 0.1 * random(10, i, 0));
			sideCones[i] = new double[] {Math.cos(angle) * distance, Math.sin(angle) * distance, size};
		}
		this.pockets = new Pocket[kind.pockets];
		for (int i = 0; i < pockets.length; i++) {
			double angle = 2 * Math.PI * (i + random(12, i, 0) * 0.8) / pockets.length;
			double t = 0.15 + 0.4 * random(13, i, 0);
			double distance = craterRadius + 10 + (radius - craterRadius) * t;
			int size = 5 + (int) (random(14, i, 0) * 4);
			int x = (int) (Math.cos(angle) * distance);
			int z = (int) (Math.sin(angle) * distance);
			// deep enough below the slope to stay closed
			int highest = Math.max(-8, top(x, z, baseY) - baseY - size - 6);
			pockets[i] = new Pocket(x, -8 + (int) ((highest + 8) * random(15, i, 0)), z, size, (int) (random(16, i, 0) * 3));
		}
	}

	public Pocket[] pockets() {
		return pockets.clone();
	}

	/** Blocks from the axis beyond which nothing is placed. */
	public int reach() {
		return (int) Math.ceil(radius * MAX_STRETCH) + 1;
	}

	/** Distance from the axis as a share of the way from the crater rim (0) to the foot (1) in that direction. */
	public double slope(int dx, int dz) {
		double distance = Math.sqrt(dx * dx + dz * dz);
		double angle = Math.atan2(dz, dx);
		double foot = radius * (0.95 + 0.14 * Math.sin(angle * 2 + random(4, 0, 0) * 6.28) * random(4, 1, 0) + (noise(dx, dz, 32, 5) - 0.5) * 0.28);
		return (distance - craterRadius) / (Math.min(foot, radius * MAX_STRETCH) - craterRadius);
	}

	/** Height of the plain mountain as a share of the full height. */
	private double rise(double t) {
		double k = kind.steepness;
		return t >= 1 ? 0 : t <= 0 ? 1 : (Math.exp(-k * t) - Math.exp(-k)) / (1 - Math.exp(-k));
	}

	/** Y of the highest solid block (or lava in a stream), or {@code ground} where the mountain does not rise above it. */
	public int top(int dx, int dz, int ground) {
		double distance = Math.sqrt(dx * dx + dz * dz);
		if (distance < craterRadius) {
			return craterFloor(dx, dz, distance);
		}
		double t = slope(dx, dz);
		if (t >= 1) {
			return ground;
		}
		// ridges and gullies run down the sides; they fade out at the rim and at the foot
		double angle = Math.atan2(dz, dx);
		double warp = 3.5 * noise(dx, dz, 28, 6);
		double ridge = Math.sin(angle * 11 + warp + random(5, 0, 0) * 6.28) * 0.10 + Math.sin(angle * 5 + random(5, 1, 0) * 6.28) * 0.08;
		double middle = 4 * t * (1 - t);
		double y = height * rise(t) * (1 + ridge * middle) + (noise(dx, dz, 9, 7) - 0.5) * 9 * Math.min(1, middle + 0.1);
		for (double[] cone : sideCones) {
			double off = Math.hypot(dx - cone[0], dz - cone[1]) / cone[2];
			if (off < 1) {
				// a small cone with a dimple at its top
				y += cone[2] * (0.9 * (1 - off) - Math.max(0, 0.25 - off) * 1.8);
			}
		}
		y += rim(angle) * Math.max(0, 1 - t * 4);
		double blend = (1 - t) * (1 - t) * (1 + 2 * t);
		int top = Math.max(ground, (int) Math.round(ground + (baseY - ground) * blend + y));
		if (t < 0.06) {
			top = Math.max(top, lakeY + 2); // the rim always holds the lake
		}
		return stream(dx, dz) ? Math.min(top, lakeY) : top;
	}

	/** How much the crater rim rises above (or dips below) its mean height: eruptions leave it broken and lopsided. */
	private double rim(double angle) {
		double wave = Math.sin(angle + random(18, 0, 0) * 6.28) + 0.6 * Math.sin(angle * 3 + random(18, 1, 0) * 6.28)
			+ 0.4 * Math.sin(angle * 7 + random(18, 2, 0) * 6.28);
		return wave * height * 0.035;
	}

	private int craterFloor(int dx, int dz, double distance) {
		int floor = lakeY - lakeDepth;
		if (stream(dx, dz)) {
			return floor;
		}
		double wall = distance / craterRadius;
		double y = floor + Math.pow(wall, kind == VolcanoKind.CALDERA ? 7 : 4) * (baseY + height + rim(Math.atan2(dz, dx)) - floor);
		if (kind == VolcanoKind.CALDERA) {
			// a young cone stands in the lake
			double off = wall / 0.42;
			y = Math.max(y, floor + (lakeDepth + 16) * (1 - off) - Math.max(0, 0.22 - off) * 70);
		} else if (kind == VolcanoKind.ANCIENT) {
			y += noise(dx, dz, 5, 17) * 4;
		}
		return (int) Math.round(y);
	}

	/** Whether a stream of lava runs here, winding from the crater down to a part of the slope. */
	public boolean stream(int dx, int dz) {
		double distance = Math.sqrt(dx * dx + dz * dz);
		if (distance < craterRadius * 0.6) {
			return false;
		}
		double angle = Math.atan2(dz, dx);
		for (int i = 0; i < streamAngles.length; i++) {
			double along = (distance - craterRadius) / (radius - craterRadius);
			if (along > streamLengths[i]) {
				continue;
			}
			double course = streamAngles[i] + 0.12 * Math.sin(distance / 11.0 + i * 2);
			double off = Math.abs(Math.IEEEremainder(angle - course, 2 * Math.PI)) * distance;
			if (off < 2.6 - 1.2 * Math.max(0, along)) {
				return true;
			}
		}
		return false;
	}

	public boolean inCrater(int dx, int dz) {
		return dx * dx + dz * dz < craterRadius * craterRadius;
	}

	/** Smooth noise in 0..1 with features of about {@code cell} blocks. */
	public double noise(int dx, int dz, int cell, int salt) {
		int ix = Math.floorDiv(dx, cell);
		int iz = Math.floorDiv(dz, cell);
		double tx = (double) Math.floorMod(dx, cell) / cell;
		double tz = (double) Math.floorMod(dz, cell) / cell;
		tx = tx * tx * (3 - 2 * tx);
		tz = tz * tz * (3 - 2 * tz);
		double near = random(salt, ix, iz) * (1 - tx) + random(salt, ix + 1, iz) * tx;
		double far = random(salt, ix, iz + 1) * (1 - tx) + random(salt, ix + 1, iz + 1) * tx;
		return near * (1 - tz) + far * tz;
	}

	/** Repeatable random number in 0..1 for a position. */
	public double random(int a, int b, int c) {
		long h = seed ^ (a * 0x9E3779B97F4A7C15L) ^ (b * 0xC2B2AE3D27D4EB4FL) ^ (c * 0x165667B19E3779F9L);
		h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
		h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
		return ((h ^ (h >>> 31)) >>> 11) * 0x1.0p-53;
	}
}

package dev.hemicraft.redstone.wire;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Boxes of a face wire, shared by the outline shape (server and client) and the client model. Coordinates are
 * block-local (0..1). A wire lies flat on face {@code face}; it has a centre piece and an arm towards every linked side.
 * An unconnected wire shows a cross, a wire linked on one side runs straight through. Arms around an outside corner
 * reach past the block edge by the wire height so they meet the wire on the other face.
 */
public final class WireGeometry {
	private WireGeometry() {
	}

	/** Sides that get an arm: the links, a straight line for one link, a cross for none. */
	public static int arms(Direction face, int links) {
		int count = Integer.bitCount(links);
		if (count == 0) {
			int all = 0;
			for (Direction d : Direction.values()) {
				if (d.getAxis() != face.getAxis()) {
					all |= 1 << d.ordinal();
				}
			}
			return all;
		}
		if (count == 1) {
			Direction only = Direction.values()[Integer.numberOfTrailingZeros(links)];
			return links | 1 << only.getOpposite().ordinal();
		}
		return links;
	}

	public static List<AABB> boxes(Direction face, WireKind kind, int links, int external) {
		List<AABB> boxes = new ArrayList<>(5);
		double w = kind.width() / 32.0;
		double h = kind.height() / 16.0;
		boxes.add(box(face, null, w, h, false));
		int arms = arms(face, links);
		for (Direction side : Direction.values()) {
			if ((arms & 1 << side.ordinal()) != 0) {
				boxes.add(box(face, side, w, h, (external & 1 << side.ordinal()) != 0));
			}
		}
		return boxes;
	}

	public static VoxelShape shape(Direction face, WireKind kind, int links, int external) {
		VoxelShape shape = Shapes.empty();
		for (AABB box : boxes(face, kind, links, external)) {
			shape = Shapes.or(shape, Shapes.create(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ));
		}
		return shape.optimize();
	}

	private static AABB box(Direction face, Direction arm, double halfWidth, double height, boolean external) {
		double[] min = new double[3];
		double[] max = new double[3];
		for (Direction.Axis axis : Direction.Axis.values()) {
			int i = axis.ordinal();
			if (axis == face.getAxis()) {
				boolean positive = face.getAxisDirection() == Direction.AxisDirection.POSITIVE;
				min[i] = positive ? 1 - height : 0;
				max[i] = positive ? 1 : height;
			} else if (arm != null && axis == arm.getAxis()) {
				boolean positive = arm.getAxisDirection() == Direction.AxisDirection.POSITIVE;
				double reach = external ? height : 0;
				min[i] = positive ? 0.5 + halfWidth : -reach;
				max[i] = positive ? 1 + reach : 0.5 - halfWidth;
			} else {
				min[i] = 0.5 - halfWidth;
				max[i] = 0.5 + halfWidth;
			}
		}
		return new AABB(min[0], min[1], min[2], max[0], max[1], max[2]);
	}
}

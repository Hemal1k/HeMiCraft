package dev.hemicraft.machine;

import java.util.Locale;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * What pipes, hoppers and upgrades may do on each side of a machine (ADR-0053), as two bits per side. Sides are counted from the
 * machine's front, so they turn with it and can be copied to a machine that faces another way.
 */
public final class MachineSides {
	public static final String TEXT = "gui.hemicraft.sides";

	public enum Side {
		FRONT, BACK, LEFT, RIGHT, TOP, BOTTOM;

		public String key() {
			return TEXT + "." + name().toLowerCase(Locale.ROOT);
		}

		/** The side of a block in that state that lies in {@code direction}. Left and right as seen by someone in front of it. */
		public static Side of(BlockState state, Direction direction) {
			if (direction.getAxis() == Direction.Axis.Y) {
				return direction == Direction.UP ? TOP : BOTTOM;
			}
			Direction front = state.getValueOrElse(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
			return direction == front ? FRONT : direction == front.getOpposite() ? BACK : direction == front.getClockWise() ? LEFT : RIGHT;
		}
	}

	public enum Mode {
		BOTH, INPUT, OUTPUT, CLOSED;

		public String key() {
			return TEXT + "." + name().toLowerCase(Locale.ROOT);
		}

		public boolean in() {
			return this == BOTH || this == INPUT;
		}

		public boolean out() {
			return this == BOTH || this == OUTPUT;
		}
	}

	private MachineSides() {
	}

	public static Mode get(int sides, Side side) {
		return Mode.values()[sides >> side.ordinal() * 2 & 3];
	}

	public static int set(int sides, Side side, Mode mode) {
		int shift = side.ordinal() * 2;
		return sides & ~(3 << shift) | mode.ordinal() << shift;
	}

	public static Component text(int sides, Side side) {
		return Component.translatable(TEXT, Component.translatable(side.key()), Component.translatable(get(sides, side).key()));
	}
}

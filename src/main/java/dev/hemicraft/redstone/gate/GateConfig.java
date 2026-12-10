package dev.hemicraft.redstone.gate;

import net.minecraft.network.chat.Component;

/** Human readable gate configuration, shown when a player cycles it. */
public final class GateConfig {
	private GateConfig() {
	}

	public static Component describe(GateKind kind, int shape) {
		return switch (kind) {
			case OR, NOR, AND, NAND -> Component.translatable("gate.hemicraft.inputs", sides(kind.inputs(shape)));
			case NOT, BUFFER -> Component.translatable("gate.hemicraft.outputs", sides(kind.outputs(shape)));
			case REPEATER -> Component.translatable("gate.hemicraft.delay", ticks(GateLogic.REPEATER_DELAYS[shape]));
			case TIMER, SEQUENCER, STATE_CELL -> Component.translatable("gate.hemicraft.interval", ticks(GateLogic.interval(shape)));
			case COUNTER -> Component.translatable("gate.hemicraft.max", GateLogic.COUNTER_MAX[shape]);
			case LIGHT_SENSOR -> Component.translatable("gate.hemicraft.light." + shape);
			case COMPARATOR -> Component.translatable("gate.hemicraft.comparator." + shape);
			case RS_LATCH, TRANSPARENT_LATCH -> Component.translatable("gate.hemicraft.mirrored." + shape);
			default -> Component.empty();
		};
	}

	private static Component ticks(int ticks) {
		return Component.translatable("gate.hemicraft.seconds", String.format(java.util.Locale.ROOT, "%.2f", ticks / 20.0));
	}

	private static Component sides(int mask) {
		Component text = Component.empty();
		boolean first = true;
		String[] keys = {"front", "right", "back", "left"};
		for (int side = 0; side < 4; side++) {
			if ((mask & 1 << side) != 0) {
				text = Component.empty().append(text).append(first ? "" : ", ")
					.append(Component.translatable("gate.hemicraft.side." + keys[side]));
				first = false;
			}
		}
		return text;
	}
}

package dev.hemicraft.machine;

import net.minecraft.world.item.Item;

/** Machine upgrade; machines read the stack counts in their upgrade slots (see {@link Upgrades}). */
public class UpgradeItem extends Item {
	public enum Type {
		/** Processing time ×0.7 and energy per operation ×1.6 per item (multiplicative, as in IC2). */
		OVERCLOCKER,
		/** Raises the accepted voltage tier by one per item. */
		TRANSFORMER,
		/** Adds 10 000 EU of buffer per item. */
		ENERGY_STORAGE,
		/** Pushes outputs into adjacent inventories. */
		EJECTOR,
		/** Pulls inputs from adjacent inventories. */
		PULLING
	}

	private final Type type;

	public UpgradeItem(Type type, Properties properties) {
		super(properties);
		this.type = type;
	}

	public Type type() {
		return type;
	}

	/** Translation key of the effect line shown in the tooltip. */
	public static String tooltipKey(Type type) {
		return "tooltip.hemicraft.upgrade." + type.name().toLowerCase(java.util.Locale.ROOT);
	}
}

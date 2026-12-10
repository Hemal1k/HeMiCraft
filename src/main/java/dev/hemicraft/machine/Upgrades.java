package dev.hemicraft.machine;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.ItemStack;

/** Counts of the upgrades in a machine and the modifiers derived from them (IC2 rules). */
public record Upgrades(int overclockers, int transformers, int storage, boolean ejector, boolean pulling) {
	public static final Upgrades NONE = new Upgrades(0, 0, 0, false, false);
	/** Energy added by one energy storage upgrade. */
	public static final long STORAGE_PER_UPGRADE = 10_000;
	/** Overclockers beyond this have no further effect (time would round to 1 tick anyway). */
	public static final int MAX_OVERCLOCKERS = 16;

	public static Upgrades of(List<ItemStack> stacks) {
		Map<UpgradeItem.Type, Integer> counts = new EnumMap<>(UpgradeItem.Type.class);
		for (ItemStack stack : stacks) {
			if (stack.getItem() instanceof UpgradeItem upgrade) {
				counts.merge(upgrade.type(), stack.getCount(), Integer::sum);
			}
		}
		return new Upgrades(Math.min(MAX_OVERCLOCKERS, counts.getOrDefault(UpgradeItem.Type.OVERCLOCKER, 0)),
			counts.getOrDefault(UpgradeItem.Type.TRANSFORMER, 0), counts.getOrDefault(UpgradeItem.Type.ENERGY_STORAGE, 0),
			counts.containsKey(UpgradeItem.Type.EJECTOR), counts.containsKey(UpgradeItem.Type.PULLING));
	}

	/** How many times faster the machine works: 1 / 0.7^n. */
	public double speed() {
		return Math.pow(1 / 0.7, overclockers);
	}

	/** Energy for one job with overclockers: base × 1.6^n. */
	public long cost(long base) {
		return Math.round(base * Math.pow(1.6, overclockers));
	}

	/** Most EU a machine that saves up for its jobs may draw per tick: faster and dearer jobs need both factors. */
	public long draw(long base) {
		return Math.round(base * speed() * Math.pow(1.6, overclockers));
	}

	/** Processing time with overclockers: base × 0.7^n, at least one tick. */
	public int time(int base) {
		return Math.max(1, (int) Math.round(base * Math.pow(0.7, overclockers)));
	}

	/** Energy per tick with overclockers: total energy per operation grows ×1.6 per item while time shrinks ×0.7. */
	public long energyPerTick(long base, int baseTime) {
		double perOperation = base * baseTime * Math.pow(1.6, overclockers);
		return Math.max(1, Math.round(perOperation / time(baseTime)));
	}
}

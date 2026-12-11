package dev.hemicraft.logistics.engine;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.level.material.Fluid;
import org.jspecify.annotations.Nullable;

/** Fluids a combustion engine burns: power when warm and how long one bucket lasts. */
public final class CombustionFuels {
	public record Fuel(long milliEuPerTick, int ticksPerBucket) {
	}

	private static final Map<Fluid, Fuel> FUELS = new HashMap<>();

	private CombustionFuels() {
	}

	/** Registers a fuel (one fluid covers its source and flowing states). */
	public static void register(Fluid fluid, long milliEuPerTick, int ticksPerBucket) {
		FUELS.put(fluid, new Fuel(milliEuPerTick, ticksPerBucket));
	}

	public static @Nullable Fuel get(Fluid fluid) {
		return FUELS.get(fluid);
	}

	public static Map<Fluid, Fuel> all() {
		return Map.copyOf(FUELS);
	}
}

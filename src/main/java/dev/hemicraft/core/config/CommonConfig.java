package dev.hemicraft.core.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import dev.hemicraft.HeMiCraft;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Server-side balance and world settings, stored in {@code config/hemicraft/common.json}.
 * Missing keys get their default values; the file is rewritten so new options appear for the admin.
 */
public final class CommonConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private static CommonConfig instance = new CommonConfig();
	private static Path file;
	/** The file could not be read; it stays as it is for its owner to repair. */
	private static boolean invalid;

	private static final int VERSION = 1;

	/** Version of the file; 0 before 1.11. */
	private int version;
	public Worldgen worldgen = new Worldgen();
	public Energy energy = new Energy();
	public Logistics logistics = new Logistics();
	public Nuclear nuclear = new Nuclear();
	public Gameplay gameplay = new Gameplay();

	/** What happens when a packet larger than a machine's tier arrives (docs/design/energy.md §2). */
	public enum Overvoltage { SWITCH_OFF, EXPLODE, BURN_OUT, IGNORE }

	public static final class Energy {
		public Overvoltage overvoltage = Overvoltage.SWITCH_OFF;
		/** Cables carrying a packet above their capacity burn. */
		public boolean cableBurn = true;
		/** Explosion power for {@link Overvoltage#EXPLODE}, 0–4; 0 destroys only the machine. */
		public float explosionPower = 2.0F;
	}

	/** BuildCraft-style machines (Phase 6). */
	public static final class Logistics {
		/** Engines that reach their maximum heat explode instead of only stopping. */
		public boolean engineOverheatExplode = false;
		/** Quarries keep the chunks of their area loaded while they work. */
		public boolean quarryChunkLoading = true;
	}

	/** Nuclear reactor (ADR-0023). */
	public static final class Nuclear {
		/** A melting-down reactor explodes; when false it only destroys itself and its contents. */
		public boolean reactorExplosions = true;
		/** A hot hull sets fire, boils water, poisons and turns blocks into lava around the reactor. */
		public boolean reactorHeatEffects = true;
	}

	public static final class Gameplay {
		/** New players find the Engineer's Manual in their inventory. */
		public boolean manualForNewPlayers = true;
	}

	public static final class Worldgen {
		/** Ruined factories, oil rigs, wind stations, bunkers and lost towns (ADR-0042). */
		public boolean ruins = true;
		/** The driest savannas are oil barrens. */
		public boolean oilBarrens = true;
		/** Headframes with a shaft down to every other mineshaft. */
		public boolean mineHeads = true;
		/** An engineer's workshop among the houses of villages. */
		public boolean villageWorkshops = true;
		public boolean tinOre = true;
		public boolean silverOre = true;
		public boolean leadOre = true;
		public boolean uraniumOre = true;
		public boolean electrotineOre = true;
		public boolean rubyOre = true;
		public boolean sapphireOre = true;
		public boolean peridotOre = true;
		public boolean marble = true;
		public boolean rubberTrees = true;
		public boolean oilWells = true;
		/** Volcanoes as big as mountains (ADR-0036). */
		public boolean volcanoes = true;
		/** Underground rooms in a marble shell (ADR-0034). */
		public boolean marbleCaves = true;
		/** Tunnels as before Minecraft 1.18 instead of huge caverns, over the full depth of the world (ADR-0037). */
		public boolean classicCaves = true;
	}

	public static CommonConfig get() {
		return instance;
	}

	/** Loads (or creates) the config file. Invalid files are kept untouched and defaults are used. */
	public static void load(Path configDir) {
		file = configDir.resolve(HeMiCraft.MOD_ID).resolve("common.json");
		invalid = false;
		CommonConfig loaded = new CommonConfig();
		if (Files.exists(file)) {
			try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
				CommonConfig parsed = GSON.fromJson(reader, CommonConfig.class);
				if (parsed != null) {
					loaded = parsed;
					loaded.fillMissing();
					loaded.update();
				}
			} catch (IOException | JsonParseException e) {
				HeMiCraft.LOGGER.error("Invalid config {}, using defaults", file, e);
				invalid = true;
				instance = loaded;
				return;
			}
		}
		instance = loaded;
		loaded.save();
	}

	public void save() {
		if (file == null || invalid) {
			return;
		}
		version = VERSION;
		try {
			Files.createDirectories(file.getParent());
			try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
				GSON.toJson(this, writer);
			}
		} catch (IOException e) {
			HeMiCraft.LOGGER.warn("Could not write config {}", file, e);
		}
	}

	/** Files written before 1.11 hold the old default, which made machines explode. */
	private void update() {
		if (version < 1 && energy.overvoltage == Overvoltage.EXPLODE) {
			energy.overvoltage = Overvoltage.SWITCH_OFF;
		}
	}

	/** Gson leaves sections null when they are missing from the file. */
	void fillMissing() {
		if (worldgen == null) {
			worldgen = new Worldgen();
		}
		if (energy == null) {
			energy = new Energy();
		}
		if (logistics == null) {
			logistics = new Logistics();
		}
		if (nuclear == null) {
			nuclear = new Nuclear();
		}
		if (gameplay == null) {
			gameplay = new Gameplay();
		}
		if (energy.overvoltage == null) {
			energy.overvoltage = Overvoltage.SWITCH_OFF;
		}
		energy.explosionPower = Math.max(0.0F, Math.min(4.0F, energy.explosionPower));
	}

	static String toJson(CommonConfig config) {
		return GSON.toJson(config);
	}

	static CommonConfig fromJson(String json) {
		CommonConfig config = GSON.fromJson(json, CommonConfig.class);
		config.fillMissing();
		return config;
	}
}

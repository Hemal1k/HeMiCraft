package dev.hemicraft.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import dev.hemicraft.HeMiCraft;
import dev.hemicraft.client.map.MapSettings;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/** Client-only settings in {@code config/hemicraft/client.json}, loaded on first use. */
public final class ClientConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private static ClientConfig instance;

	/**
	 * Repaint our recoloured textures from the active resource packs at their resolution (ADR-0027). Off: always use
	 * the 16x textures in the jar.
	 */
	public boolean regenerateTextures = true;

	/** Working machines can be heard close by. */
	public boolean machineSounds = true;

	/** Minimap and world map (ADR-0041). */
	public MapSettings map = new MapSettings();

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve(HeMiCraft.MOD_ID).resolve("client.json");
	}

	public static synchronized ClientConfig get() {
		if (instance == null) {
			instance = load(file());
		}
		return instance;
	}

	private static ClientConfig load(Path file) {
		ClientConfig config = new ClientConfig();
		if (Files.exists(file)) {
			try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
				ClientConfig parsed = GSON.fromJson(reader, ClientConfig.class);
				return parsed != null ? parsed : config;
			} catch (IOException | JsonParseException e) {
				HeMiCraft.LOGGER.error("Invalid config {}, using defaults", file, e);
				return config;
			}
		}
		config.save();
		return config;
	}

	public void save() {
		Path file = file();
		try {
			Files.createDirectories(file.getParent());
			try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
				GSON.toJson(this, writer);
			}
		} catch (IOException e) {
			HeMiCraft.LOGGER.warn("Could not write config {}", file, e);
		}
	}
}

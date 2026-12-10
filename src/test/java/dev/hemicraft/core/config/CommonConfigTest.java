package dev.hemicraft.core.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class CommonConfigTest {
	@Test
	void missingSectionGetsDefaults() {
		CommonConfig config = CommonConfig.fromJson("{}");
		assertNotNull(config.worldgen);
		assertTrue(config.worldgen.rubberTrees);
	}

	@Test
	void missingKeysKeepDefaults() {
		CommonConfig config = CommonConfig.fromJson("{\"worldgen\":{\"tinOre\":false}}");
		assertFalse(config.worldgen.tinOre);
		assertTrue(config.worldgen.leadOre);
	}

	@Test
	void loadCreatesFileAndReadsValues(@TempDir Path dir) throws IOException {
		CommonConfig.load(dir);
		Path file = dir.resolve("hemicraft").resolve("common.json");
		assertTrue(Files.exists(file));
		Files.writeString(file, "{\"worldgen\":{\"marble\":false}}", StandardCharsets.UTF_8);
		CommonConfig.load(dir);
		assertFalse(CommonConfig.get().worldgen.marble);
		assertTrue(Files.readString(file, StandardCharsets.UTF_8).contains("rubberTrees"), "missing keys are written back");
	}

	@Test
	void invalidFileFallsBackToDefaultsAndIsKept(@TempDir Path dir) throws IOException {
		Path file = dir.resolve("hemicraft").resolve("common.json");
		Files.createDirectories(file.getParent());
		Files.writeString(file, "{ not json", StandardCharsets.UTF_8);
		CommonConfig.load(dir);
		assertTrue(CommonConfig.get().worldgen.tinOre);
		assertTrue(Files.readString(file, StandardCharsets.UTF_8).startsWith("{ not json"));
	}
}

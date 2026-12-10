package dev.hemicraft.client.map;

import com.mojang.blaze3d.platform.NativeImage;
import dev.hemicraft.HeMiCraft;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import org.jspecify.annotations.Nullable;

/**
 * The explored map of one world: PNG tiles per dimension and layer. Single-player maps live in the save folder, so they
 * are copied and deleted with the world; maps of servers live in the game folder.
 */
final class MapStore {
	static final String SURFACE = "surface";
	/** Regions kept in memory (256 KB each). */
	private static final int MAX_REGIONS = 500;

	final Path root;
	private final ExecutorService io = Executors.newSingleThreadExecutor(Thread.ofPlatform().daemon().name("HeMiCraft map").factory());
	private final LinkedHashMap<Key, MapRegion> regions = new LinkedHashMap<>(64, 0.75F, true);
	/** Files on disk per layer folder, so unexplored land costs nothing. */
	private final Map<String, Set<String>> files = new HashMap<>();

	private record Key(String layer, int x, int z) {
		String file() {
			return x + "." + z + ".png";
		}
	}

	private MapStore(Path root) {
		this.root = root;
	}

	static MapStore open(Minecraft client) {
		IntegratedServer local = client.getSingleplayerServer();
		if (local != null) {
			return new MapStore(local.getWorldPath(LevelResource.ROOT).normalize().resolve("hemicraft_map"));
		}
		ServerData server = client.getCurrentServer();
		String name = server == null ? "unknown" : server.ip.replaceAll("[^A-Za-z0-9.-]", "_");
		return new MapStore(client.gameDirectory.toPath().resolve("hemicraft").resolve("map").resolve(name));
	}

	/** Folder name of a layer in a dimension. */
	static String layer(Level level, String name) {
		return level.dimension().identifier().toDebugFileName() + "/" + name;
	}

	/** The region that holds a block; null if nothing is known there and {@code create} is false. */
	@Nullable MapRegion region(String layer, int blockX, int blockZ, boolean create) {
		Key key = new Key(layer, Math.floorDiv(blockX, MapRegion.SIZE), Math.floorDiv(blockZ, MapRegion.SIZE));
		MapRegion region = regions.get(key);
		if (region != null) {
			return region;
		}
		boolean saved = files.computeIfAbsent(layer, this::list).contains(key.file());
		if (!saved && !create) {
			return null;
		}
		MapRegion opened = new MapRegion();
		regions.put(key, opened);
		if (saved) {
			Path file = root.resolve(layer).resolve(key.file());
			io.execute(() -> load(file, key, opened));
		}
		return opened;
	}

	private void load(Path file, Key key, MapRegion region) {
		try (InputStream in = Files.newInputStream(file)) {
			NativeImage image = NativeImage.read(in);
			Minecraft.getInstance().execute(() -> {
				try (image) {
					if (regions.get(key) == region) {
						region.merge(image);
					}
				}
			});
		} catch (IOException e) {
			HeMiCraft.LOGGER.warn("Cannot read map tile {}", file, e);
		}
	}

	private Set<String> list(String layer) {
		Set<String> names = new HashSet<>();
		Path folder = root.resolve(layer);
		if (Files.isDirectory(folder)) {
			try (Stream<Path> content = Files.list(folder)) {
				content.forEach(path -> names.add(path.getFileName().toString()));
			} catch (IOException e) {
				HeMiCraft.LOGGER.warn("Cannot list map folder {}", folder, e);
			}
		}
		return names;
	}

	/** Writes changed regions and drops the ones not seen for longest. Call between frames. */
	void save() {
		regions.forEach(this::write);
		Iterator<MapRegion> oldest = regions.values().iterator();
		for (int surplus = regions.size() - MAX_REGIONS; surplus > 0; surplus--) {
			oldest.next().close();
			oldest.remove();
		}
	}

	private void write(Key key, MapRegion region) {
		NativeImage image = region.snapshot();
		if (image == null) {
			return;
		}
		files.computeIfAbsent(key.layer, this::list).add(key.file());
		Path file = root.resolve(key.layer).resolve(key.file());
		io.execute(() -> {
			try (image) {
				Files.createDirectories(file.getParent());
				image.writeToFile(file);
			} catch (IOException e) {
				HeMiCraft.LOGGER.warn("Cannot write map tile {}", file, e);
			}
		});
	}

	/** Saves everything and waits for it: the world folder may be moved or deleted right after. */
	void close() {
		regions.forEach(this::write);
		regions.values().forEach(MapRegion::close);
		regions.clear();
		io.shutdown();
		try {
			if (!io.awaitTermination(20, TimeUnit.SECONDS)) {
				HeMiCraft.LOGGER.warn("The map is still being written");
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}
}

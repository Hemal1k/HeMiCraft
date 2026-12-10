package dev.hemicraft.client.map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import dev.hemicraft.HeMiCraft;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** The waypoints of one world, in {@code waypoints.json} next to the map tiles. */
final class Waypoints {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private final Path file;
	final List<Waypoint> all = new ArrayList<>();

	Waypoints(Path root) {
		file = root.resolve("waypoints.json");
		if (Files.exists(file)) {
			try {
				Waypoint[] saved = GSON.fromJson(Files.readString(file), Waypoint[].class);
				if (saved != null) {
					all.addAll(List.of(saved));
				}
			} catch (IOException | JsonParseException | NullPointerException e) {
				HeMiCraft.LOGGER.warn("Cannot read waypoints {}", file, e);
			}
		}
	}

	static String dimension(Level level) {
		return level.dimension().identifier().toString();
	}

	List<Waypoint> visible(Level level) {
		String dimension = dimension(level);
		return all.stream().filter(waypoint -> !waypoint.hidden && dimension.equals(waypoint.dimension)).toList();
	}

	/** Marks the place of a death; the previous mark is replaced. */
	void death(Level level, BlockPos pos, String name) {
		all.removeIf(waypoint -> Waypoint.DEATH.equals(waypoint.kind));
		Waypoint waypoint = new Waypoint(name, dimension(level), pos, 0xD03030);
		waypoint.kind = Waypoint.DEATH;
		all.add(waypoint);
		save();
	}

	/** Sets the one destination; the previous one goes. */
	void target(Level level, BlockPos pos, String name) {
		all.removeIf(waypoint -> Waypoint.TARGET.equals(waypoint.kind));
		Waypoint waypoint = new Waypoint(name, dimension(level), pos, 0xF2C230);
		waypoint.kind = Waypoint.TARGET;
		all.add(waypoint);
		save();
	}

	/** A destination within 4 blocks (any height) is reached and goes away. */
	void reached(Level level, BlockPos player) {
		String dimension = dimension(level);
		if (all.removeIf(waypoint -> Waypoint.TARGET.equals(waypoint.kind) && dimension.equals(waypoint.dimension)
				&& Math.abs(waypoint.x - player.getX()) <= 4 && Math.abs(waypoint.z - player.getZ()) <= 4)) {
			save();
		}
	}

	void save() {
		try {
			Files.createDirectories(file.getParent());
			Files.writeString(file, GSON.toJson(all));
		} catch (IOException e) {
			HeMiCraft.LOGGER.warn("Cannot write waypoints {}", file, e);
		}
	}
}

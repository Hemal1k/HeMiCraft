package dev.hemicraft.client.map;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import dev.hemicraft.HeMiCraft;
import dev.hemicraft.logistics.quarry.QuarryBlockEntity;
import dev.hemicraft.materials.HCTags;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jspecify.annotations.Nullable;

/** Large machines the player has seen, in {@code machines.json} next to the map tiles. They are forgotten when they are gone. */
final class MachineMarks {
	private static final Gson GSON = new Gson();
	private static final int AREA = 0xFFFFB020;
	private final Path file;
	private final List<Mark> all = new ArrayList<>();
	private boolean changed;

	/** Plain fields because Gson reads and writes it. */
	static final class Mark {
		String dimension = "";
		String block = "";
		int x;
		int y;
		int z;
		/** The digging area of a quarry: min x, min z, max x, max z. */
		int @Nullable [] area;
		private transient @Nullable ItemStack icon;

		ItemStack icon() {
			if (icon == null) {
				Identifier id = Identifier.tryParse(block);
				icon = id == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.getValue(id));
			}
			return icon;
		}

		private boolean same(Mark other) {
			return x == other.x && y == other.y && z == other.z && block.equals(other.block) && java.util.Arrays.equals(area, other.area);
		}
	}

	MachineMarks(Path root) {
		file = root.resolve("machines.json");
		if (Files.exists(file)) {
			try {
				Mark[] saved = GSON.fromJson(Files.readString(file), Mark[].class);
				if (saved != null) {
					all.addAll(List.of(saved));
				}
			} catch (IOException | JsonParseException | NullPointerException e) {
				HeMiCraft.LOGGER.warn("Cannot read machines {}", file, e);
			}
		}
	}

	List<Mark> in(Level level) {
		String dimension = Waypoints.dimension(level);
		return all.stream().filter(mark -> dimension.equals(mark.dimension)).toList();
	}

	/** Compares the marks of all loaded chunks around {@code middle} with the machines that stand there. */
	void scan(Level level, ChunkPos middle, int distance) {
		String dimension = Waypoints.dimension(level);
		for (int x = middle.x() - distance; x <= middle.x() + distance; x++) {
			for (int z = middle.z() - distance; z <= middle.z() + distance; z++) {
				if (level.hasChunk(x, z)) {
					scan(dimension, level.getChunk(x, z));
				}
			}
		}
	}

	private void scan(String dimension, LevelChunk chunk) {
		List<Mark> found = new ArrayList<>();
		for (BlockEntity entity : chunk.getBlockEntities().values()) {
			if (entity.getBlockState().is(HCTags.SHOWN_ON_MAP)) {
				found.add(mark(dimension, entity));
			}
		}
		int x = chunk.getPos().x();
		int z = chunk.getPos().z();
		List<Mark> known = all.stream().filter(mark -> mark.x >> 4 == x && mark.z >> 4 == z && dimension.equals(mark.dimension)).toList();
		if (known.size() != found.size() || !found.stream().allMatch(mark -> known.stream().anyMatch(mark::same))) {
			all.removeAll(known);
			all.addAll(found);
			changed = true;
		}
	}

	private static Mark mark(String dimension, BlockEntity entity) {
		Mark mark = new Mark();
		BlockPos pos = entity.getBlockPos();
		mark.dimension = dimension;
		mark.block = BuiltInRegistries.BLOCK.getKey(entity.getBlockState().getBlock()).toString();
		mark.x = pos.getX();
		mark.y = pos.getY();
		mark.z = pos.getZ();
		if (entity instanceof QuarryBlockEntity quarry && quarry.stage() != QuarryBlockEntity.Stage.NEW) {
			mark.area = java.util.Arrays.copyOf(quarry.area(), 4);
		}
		return mark;
	}

	void save() {
		if (!changed) {
			return;
		}
		changed = false;
		try {
			Files.createDirectories(file.getParent());
			Files.writeString(file, GSON.toJson(all));
		} catch (IOException e) {
			HeMiCraft.LOGGER.warn("Cannot write machines {}", file, e);
		}
	}

	/** The outline of a digging area; corners in GUI pixels. */
	static void area(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom) {
		graphics.fill(left, top, right, top + 1, AREA);
		graphics.fill(left, bottom - 1, right, bottom, AREA);
		graphics.fill(left, top, left + 1, bottom, AREA);
		graphics.fill(right - 1, top, right, bottom, AREA);
	}

	static void icon(GuiGraphicsExtractor graphics, Mark mark, int x, int y) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(0.625F);
		graphics.item(mark.icon(), -8, -8);
		graphics.pose().popMatrix();
	}
}

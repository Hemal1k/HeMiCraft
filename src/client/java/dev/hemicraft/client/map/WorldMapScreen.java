package dev.hemicraft.client.map;

import net.minecraft.server.permissions.Permissions;
import java.util.Map;
import java.util.List;
import java.util.ArrayList;
import com.mojang.blaze3d.platform.InputConstants;
import dev.hemicraft.client.ClientConfig;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

/**
 * The explored world: drag to move, scroll to zoom, right-click for a menu (waypoints, teleport). The map settings sit in
 * a panel that opens above their button.
 */
public final class WorldMapScreen extends Screen {
	private static final int BUTTON_WIDTH = 96;
	private static final int MENU_WIDTH = 124;
	private static double scale = 1;
	private double centerX;
	private double centerZ;
	private boolean caves = ClientMap.underground();
	private boolean panel;
	/** The open right-click menu: where it was opened, and the waypoint under the cursor then. */
	private @Nullable BlockPos menuAt;
	private @Nullable Waypoint menuWaypoint;
	private int menuX;
	private int menuY;

	public WorldMapScreen() {
		super(Component.translatable(MapText.TITLE));
		center();
	}

	/** The map centred on a place, as the waypoint list opens it. */
	WorldMapScreen(double x, double z) {
		super(Component.translatable(MapText.TITLE));
		centerX = x;
		centerZ = z;
	}

	private void center() {
		centerX = Minecraft.getInstance().player.getX();
		centerZ = Minecraft.getInstance().player.getZ();
	}

	@Override
	protected void init() {
		button(6, height - 24, () -> Component.translatable(caves ? MapText.CAVES : MapText.SURFACE), () -> caves = !caves);
		button(6 + BUTTON_WIDTH + 2, height - 24, () -> Component.translatable(MapText.HERE), this::center);
		button(6 + 2 * (BUTTON_WIDTH + 2), height - 24, () -> Component.translatable(MapText.LIST),
			() -> minecraft.gui.setScreen(new WaypointListScreen(this)));
		int right = width - 6 - BUTTON_WIDTH - 40;
		button(right, height - 24, () -> Component.translatable(MapText.SETTINGS).withStyle(panel ? ChatFormatting.YELLOW : ChatFormatting.WHITE), () -> {
			panel = !panel;
			rebuildWidgets();
		});
		if (panel) {
			int[] row = {0};
			toggle(right, row, MapText.MINIMAP, s -> s.minimap, s -> s.minimap = !s.minimap);
			toggle(right, row, MapText.SIDE, s -> s.rightSide, s -> s.rightSide = !s.rightSide);
			toggle(right, row, MapText.ROTATE, s -> s.rotate, s -> s.rotate = !s.rotate);
			toggle(right, row, MapText.COORDINATES, s -> s.coordinates, s -> s.coordinates = !s.coordinates);
			toggle(right, row, MapText.BIOME, s -> s.biome, s -> s.biome = !s.biome);
			toggle(right, row, MapText.CAVE_SWITCH, s -> s.caves, s -> s.caves = !s.caves);
			toggle(right, row, MapText.RADAR, s -> s.radar, s -> s.radar = !s.radar);
			toggle(right, row, MapText.RADAR_PLAYERS, s -> s.radarPlayers, s -> s.radarPlayers = !s.radarPlayers);
			toggle(right, row, MapText.RADAR_HOSTILE, s -> s.radarHostile, s -> s.radarHostile = !s.radarHostile);
			toggle(right, row, MapText.RADAR_PASSIVE, s -> s.radarPassive, s -> s.radarPassive = !s.radarPassive);
			toggle(right, row, MapText.RADAR_ON_MAP, s -> s.radarOnMap, s -> s.radarOnMap = !s.radarOnMap);
			toggle(right, row, MapText.AVATARS, s -> s.avatars, s -> s.avatars = !s.avatars);
			toggle(right, row, MapText.MACHINES, s -> s.machines, s -> s.machines = !s.machines);
			toggle(right, row, MapText.MINIMAP_WAYPOINTS, s -> s.minimapWaypoints, s -> s.minimapWaypoints = !s.minimapWaypoints);
			toggle(right, row, MapText.MARKERS, s -> s.markers, s -> s.markers = !s.markers);
			toggle(right, row, MapText.DISTANCES, s -> s.allDistances, s -> s.allDistances = !s.allDistances);
			toggle(right, row, MapText.DEATHS, s -> s.deathMarker, s -> s.deathMarker = !s.deathMarker);
			toggle(right, row, MapText.GRID, s -> s.grid, s -> s.grid = !s.grid);
			toggle(right, row, MapText.SLIME, s -> s.slimeChunks, s -> s.slimeChunks = !s.slimeChunks);
			toggle(right, row, MapText.CLOCK, s -> s.clock, s -> s.clock = !s.clock);
			place(right, row, Button.builder(sizeText(), b -> {
				ClientConfig.get().map.nextSize();
				ClientConfig.get().save();
				b.setMessage(sizeText());
			}), MapText.SIZE);
		}
		if (menuAt != null) {
			menu();
		}
	}

	/** One switch of the settings panel. */
	private void toggle(int x, int[] row, String label, Predicate<MapSettings> value, Consumer<MapSettings> change) {
		MapSettings settings = ClientConfig.get().map;
		place(x, row, Button.builder(switchText(label, value.test(settings)), b -> {
			change.accept(settings);
			ClientConfig.get().save();
			b.setMessage(switchText(label, value.test(settings)));
		}), label);
	}

	/** Puts a button of the settings panel in its place; {@code row} counts the rows from the bottom. */
	private void place(int x, int[] row, Button.Builder builder, String label) {
		// a further column to the left when the screen is too low for one
		int perColumn = Math.max(1, (height - 24 - 16) / 18);
		int column = row[0] / perColumn;
		int inColumn = row[0] % perColumn + 1;
		row[0]++;
		Button button = addRenderableWidget(builder.bounds(x - column * (BUTTON_WIDTH + 42), height - 24 - inColumn * 18, BUTTON_WIDTH + 40, 18).build());
		button.setTooltip(Tooltip.create(Component.translatable(label + ".tooltip")));
	}

	private static Component sizeText() {
		return Component.translatable(MapText.SIZE, ClientConfig.get().map.size);
	}

	private static Component switchText(String label, boolean on) {
		return Component.translatable(label).withStyle(on ? ChatFormatting.GREEN : ChatFormatting.GRAY);
	}

	private Button button(int x, int y, Supplier<Component> label, Runnable action) {
		return addRenderableWidget(Button.builder(label.get(), button -> {
			action.run();
			button.setMessage(label.get());
		}).bounds(x, y, BUTTON_WIDTH + (x + BUTTON_WIDTH + 40 >= width - 6 ? 40 : 0), 18).build());
	}

	/** The right-click menu: add or edit a waypoint, teleport (for players allowed to), center the map. */
	private void menu() {
		List<Map.Entry<Component, Runnable>> entries = new ArrayList<>();
		BlockPos at = menuAt;
		Waypoint waypoint = menuWaypoint;
		if (waypoint != null) {
			entries.add(Map.entry(Component.translatable(MapText.EDIT), () -> minecraft.gui.setScreen(new WaypointScreen(waypoint,
				new BlockPos(waypoint.x, waypoint.y, waypoint.z), this))));
			if (canTeleport()) {
				entries.add(Map.entry(Component.translatable(MapText.TELEPORT_WAYPOINT), () -> teleport(waypoint.x, waypoint.y, waypoint.z, true)));
			}
			entries.add(Map.entry(Component.translatable(MapText.HIDE), () -> {
				waypoint.hidden = true;
				ClientMap.waypoints().save();
			}));
			entries.add(Map.entry(Component.translatable(MapText.REMOVE), () -> {
				ClientMap.waypoints().all.remove(waypoint);
				ClientMap.waypoints().save();
			}));
		} else {
			entries.add(Map.entry(Component.translatable(MapText.ADD_HERE), () -> minecraft.gui.setScreen(new WaypointScreen(null, at, this))));
			entries.add(Map.entry(Component.translatable(MapText.TARGET), () -> ClientMap.waypoints().target(minecraft.level, at,
				Component.translatable(MapText.TARGET_NAME).getString())));
			if (canTeleport()) {
				entries.add(Map.entry(Component.translatable(MapText.TELEPORT), () -> teleport(at.getX(), at.getY(), at.getZ(), caves)));
			}
		}
		entries.add(Map.entry(Component.translatable(MapText.CENTER), () -> {
			centerX = at.getX() + 0.5;
			centerZ = at.getZ() + 0.5;
		}));
		int x = Math.min(menuX, width - MENU_WIDTH - 2);
		int y = Math.min(menuY, height - entries.size() * 16 - 2);
		for (int i = 0; i < entries.size(); i++) {
			Runnable action = entries.get(i).getValue();
			addRenderableWidget(Button.builder(entries.get(i).getKey(), b -> {
				closeMenu();
				action.run();
			}).bounds(x, y + i * 16, MENU_WIDTH, 16).build());
		}
	}

	private void closeMenu() {
		menuAt = null;
		menuWaypoint = null;
		rebuildWidgets();
	}

	/** Teleporting uses the /tp command, so it needs the same permission. */
	private boolean canTeleport() {
		return minecraft.player != null && minecraft.player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
	}

	/**
	 * Teleports to the place. The server picks the height (dev.hemicraft.core.MapTeleport): the top of the ground, or
	 * underground (waypoints, the cave map, the Nether) the nearest room to stand in around {@code y}.
	 */
	private void teleport(int x, int y, int z, boolean underground) {
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new dev.hemicraft.core.MapTeleport.Payload(x, y, z, underground));
		onClose();
	}

	private double blockX(double mouseX) {
		return centerX + (mouseX - width / 2.0) / scale;
	}

	private double blockZ(double mouseY) {
		return centerZ + (mouseY - height / 2.0) / scale;
	}

	private int screenX(double blockX) {
		return (int) Math.round(width / 2.0 + (blockX - centerX) * scale);
	}

	private int screenY(double blockZ) {
		return (int) Math.round(height / 2.0 + (blockZ - centerZ) * scale);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics) {
		int mouseX = graphics.mouseX();
		int mouseY = graphics.mouseY();
		float partial = graphics.partialTicks();
		MapStore store = ClientMap.store();
		graphics.fill(0, 0, width, height, 0xFF16181B);
		if (store == null || minecraft.level == null || minecraft.player == null) {
			return;
		}
		double reachX = width / 2.0 / scale;
		double reachZ = height / 2.0 / scale;
		graphics.pose().pushMatrix();
		graphics.pose().translate(width / 2F, height / 2F);
		if (caves) {
			MapView.caves(graphics, store, minecraft.level, minecraft.player.getBlockY(), centerX, centerZ, scale, reachX, reachZ);
		} else {
			MapView.layer(graphics, store, MapStore.layer(minecraft.level, MapStore.SURFACE), centerX, centerZ, scale, reachX, reachZ, -1);
		}
		graphics.pose().popMatrix();
		if (ClientConfig.get().map.slimeChunks) {
			slimeChunks(graphics);
		}
		if (ClientConfig.get().map.grid) {
			grid(graphics);
		}
		if (ClientConfig.get().map.machines) {
			machines(graphics, mouseX, mouseY);
		}
		for (Waypoint waypoint : ClientMap.waypoints().visible(minecraft.level)) {
			int x = screenX(waypoint.x + 0.5);
			int y = screenY(waypoint.z + 0.5);
			MapView.badge(graphics, font, waypoint, x, y);
			graphics.centeredText(font, waypoint.name, x, y + 8, 0xFFFFFFFF);
		}
		MapSettings settings = ClientConfig.get().map;
		if (settings.radar && settings.radarOnMap) {
			for (net.minecraft.world.entity.Entity entity : minecraft.level.entitiesForRendering()) {
				if (MapView.shown(entity, minecraft.player, settings)) {
					net.minecraft.world.phys.Vec3 pos = entity.getPosition(partial);
					MapView.dot(graphics, (float) (width / 2.0 + (pos.x - centerX) * scale), (float) (height / 2.0 + (pos.z - centerZ) * scale),
						MapView.dotColor(entity));
				}
			}
		}
		graphics.pose().pushMatrix();
		graphics.pose().translate(screenX(minecraft.player.getX()), screenY(minecraft.player.getZ()));
		MapView.arrow(graphics, (minecraft.player.getYRot() + 180) * Mth.DEG_TO_RAD);
		graphics.pose().popMatrix();
		graphics.fill(0, 0, width, 14, 0xB0101214);
		graphics.text(font, Mth.floor(blockX(mouseX)) + ", " + Mth.floor(blockZ(mouseY)), 6, 3, 0xFFFFFFFF);
		Component help = Component.translatable(MapText.HELP);
		graphics.text(font, help, width - font.width(help) - 6, 3, 0xFFB8BEC4);
	}

	/**
	 * Chunks where slimes can spawn underground, by the game's own rule; only in single player, where the seed is known,
	 * and only in the overworld.
	 */
	private void slimeChunks(GuiGraphicsExtractor graphics) {
		var server = minecraft.getSingleplayerServer();
		if (server == null || scale * 16 < 3 || minecraft.level.dimension() != net.minecraft.world.level.Level.OVERWORLD) {
			return;
		}
		long seed = server.overworld().getSeed();
		int x0 = Mth.floor(blockX(0)) >> 4, x1 = Mth.floor(blockX(width)) >> 4;
		int z0 = Mth.floor(blockZ(0)) >> 4, z1 = Mth.floor(blockZ(height)) >> 4;
		for (int cx = x0; cx <= x1; cx++) {
			for (int cz = z0; cz <= z1; cz++) {
				if (net.minecraft.world.level.levelgen.WorldgenRandom.seedSlimeChunk(cx, cz, seed, 987234911L).nextInt(10) == 0) {
					graphics.fill(screenX(cx * 16), screenY(cz * 16), screenX(cx * 16 + 16), screenY(cz * 16 + 16), 0x5040D040);
				}
			}
		}
	}

	/** Lines between chunks, or between regions of 32 chunks when chunks would be too small to see. */
	private void grid(GuiGraphicsExtractor graphics) {
		int step = scale * 16 >= 6 ? 16 : 512;
		int color = step == 16 ? 0x30FFFFFF : 0x50FFFFFF;
		for (double x = Math.floor(blockX(0) / step) * step; x <= blockX(width); x += step) {
			int sx = screenX(x);
			graphics.fill(sx, 14, sx + 1, height, color);
		}
		for (double z = Math.floor(blockZ(0) / step) * step; z <= blockZ(height); z += step) {
			int sy = screenY(z);
			graphics.fill(0, sy, width, sy + 1, color);
		}
	}

	private void machines(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		for (MachineMarks.Mark mark : ClientMap.machines().in(minecraft.level)) {
			if (mark.area != null) {
				MachineMarks.area(graphics, screenX(mark.area[0]), screenY(mark.area[1]), screenX(mark.area[2] + 1), screenY(mark.area[3] + 1));
			}
			int x = screenX(mark.x + 0.5);
			int y = screenY(mark.z + 0.5);
			MachineMarks.icon(graphics, mark, x, y);
			if (Math.abs(x - mouseX) <= 5 && Math.abs(y - mouseY) <= 5) {
				graphics.centeredText(font, mark.icon().getHoverName(), x, y + 8, 0xFFFFFFFF);
			}
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) {
			return true;
		}
		if (menuAt != null) {
			closeMenu();
			return true;
		}
		if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT && minecraft.level != null && ClientMap.store() != null) {
			int x = Mth.floor(blockX(event.x()));
			int z = Mth.floor(blockZ(event.y()));
			menuAt = new BlockPos(x, height(x, z), z);
			menuWaypoint = waypointAt(event.x(), event.y());
			menuX = (int) event.x();
			menuY = (int) event.y();
			rebuildWidgets();
			return true;
		}
		return event.button() == InputConstants.MOUSE_BUTTON_LEFT;
	}

	private @Nullable Waypoint waypointAt(double mouseX, double mouseY) {
		for (Waypoint waypoint : ClientMap.waypoints().visible(minecraft.level)) {
			if (Math.abs(screenX(waypoint.x + 0.5) - mouseX) <= 6 && Math.abs(screenY(waypoint.z + 0.5) - mouseY) <= 6) {
				return waypoint;
			}
		}
		return null;
	}

	private int height(int x, int z) {
		return !caves && minecraft.level.hasChunk(x >> 4, z >> 4) ? minecraft.level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z)
			: minecraft.player.getBlockY();
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (super.mouseDragged(event, dx, dy)) {
			return true;
		}
		centerX -= dx / scale;
		centerZ -= dy / scale;
		return true;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		double x = blockX(mouseX);
		double z = blockZ(mouseY);
		scale = Math.clamp(scrollY > 0 ? scale * 1.25 : scale / 1.25, 0.25, 8);
		centerX += x - blockX(mouseX);
		centerZ += z - blockZ(mouseY);
		return true;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}

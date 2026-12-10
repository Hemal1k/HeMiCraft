package dev.hemicraft.client.map;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/**
 * All waypoints of this dimension, nearest first, hidden ones too: show or hide each, find it on the map, edit or delete
 * it. A page at a time.
 */
final class WaypointListScreen extends Screen {
	private static final int WIDTH = 330;
	private static final int ROW = 22;
	private final Screen parent;
	private int page;

	WaypointListScreen(Screen parent) {
		super(Component.translatable(MapText.LIST_TITLE));
		this.parent = parent;
	}

	private List<Waypoint> waypoints() {
		String dimension = Waypoints.dimension(minecraft.level);
		BlockPos at = minecraft.player.blockPosition();
		return ClientMap.waypoints().all.stream().filter(waypoint -> dimension.equals(waypoint.dimension))
			.sorted(java.util.Comparator.comparingDouble(waypoint -> distance(waypoint, at))).toList();
	}

	private static double distance(Waypoint waypoint, BlockPos at) {
		return Math.sqrt(at.distSqr(new BlockPos(waypoint.x, waypoint.y, waypoint.z)));
	}

	private int perPage() {
		return Math.max(1, (height - 80) / ROW);
	}

	@Override
	protected void init() {
		List<Waypoint> all = waypoints();
		int pages = Math.max(1, (all.size() + perPage() - 1) / perPage());
		page = Math.clamp(page, 0, pages - 1);
		int left = (width - WIDTH) / 2;
		int top = 34;
		List<Waypoint> shown = all.subList(page * perPage(), Math.min(all.size(), (page + 1) * perPage()));
		for (int i = 0; i < shown.size(); i++) {
			Waypoint waypoint = shown.get(i);
			int y = top + i * ROW;
			int x = left + WIDTH - 4 * 52;
			addRenderableWidget(Button.builder(Component.translatable(waypoint.hidden ? MapText.LIST_SHOW : MapText.LIST_HIDE), b -> {
				waypoint.hidden = !waypoint.hidden;
				ClientMap.waypoints().save();
				rebuildWidgets();
			}).bounds(x, y, 50, 20).build());
			addRenderableWidget(Button.builder(Component.translatable(MapText.LIST_FIND),
				b -> minecraft.gui.setScreen(new WorldMapScreen(waypoint.x + 0.5, waypoint.z + 0.5))).bounds(x + 52, y, 50, 20).build());
			addRenderableWidget(Button.builder(Component.translatable(MapText.LIST_EDIT),
				b -> minecraft.gui.setScreen(new WaypointScreen(waypoint, new BlockPos(waypoint.x, waypoint.y, waypoint.z), this)))
				.bounds(x + 104, y, 50, 20).build());
			addRenderableWidget(Button.builder(Component.translatable(MapText.LIST_DELETE).withStyle(ChatFormatting.RED), b -> {
				ClientMap.waypoints().all.remove(waypoint);
				ClientMap.waypoints().save();
				rebuildWidgets();
			}).bounds(x + 156, y, 50, 20).build());
		}
		int bottom = height - 28;
		if (pages > 1) {
			addRenderableWidget(Button.builder(Component.literal("<"), b -> {
				page--;
				rebuildWidgets();
			}).bounds(left, bottom, 20, 20).build()).active = page > 0;
			addRenderableWidget(Button.builder(Component.literal(">"), b -> {
				page++;
				rebuildWidgets();
			}).bounds(left + 22, bottom, 20, 20).build()).active = page < pages - 1;
		}
		addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).bounds(left + WIDTH - 100, bottom, 100, 20).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
		super.extractRenderState(graphics, mouseX, mouseY, partial);
		graphics.centeredText(font, title, width / 2, 14, 0xFFFFFFFF);
		List<Waypoint> all = waypoints();
		int left = (width - WIDTH) / 2;
		if (all.isEmpty()) {
			graphics.centeredText(font, Component.translatable(MapText.LIST_EMPTY), width / 2, 50, 0xFFB8BEC4);
			return;
		}
		BlockPos at = minecraft.player.blockPosition();
		List<Waypoint> shown = all.subList(page * perPage(), Math.min(all.size(), (page + 1) * perPage()));
		for (int i = 0; i < shown.size(); i++) {
			Waypoint waypoint = shown.get(i);
			int y = 34 + i * ROW;
			MapView.badge(graphics, font, waypoint, left + 6, y + 10);
			int color = waypoint.hidden ? 0xFF808488 : 0xFFFFFFFF;
			graphics.text(font, font.plainSubstrByWidth(waypoint.name, WIDTH - 4 * 52 - 24), left + 16, y + 2, color);
			graphics.text(font, waypoint.x + " " + waypoint.y + " " + waypoint.z + "  " + Math.round(distance(waypoint, at)) + " m", left + 16, y + 12,
				0xFF9098A0);
		}
		int pages = Math.max(1, (all.size() + perPage() - 1) / perPage());
		if (pages > 1) {
			graphics.text(font, Component.translatable(MapText.LIST_PAGE, page + 1, pages), left + 48, height - 22, 0xFFB8BEC4);
		}
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}

package dev.hemicraft.client.map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import org.jspecify.annotations.Nullable;
import net.minecraft.client.renderer.blockentity.AbstractSignRenderer;

/** Creates or edits a waypoint; nothing changes until it is confirmed. */
final class WaypointScreen extends Screen {
	private static final int WIDTH = 200;
	private final @Nullable Waypoint edited;
	private final @Nullable Screen parent;
	private final Waypoint draft;
	private EditBox name;
	private EditBox position;

	WaypointScreen(@Nullable Waypoint edited, BlockPos pos, @Nullable Screen parent) {
		super(Component.translatable(MapText.WAYPOINT));
		this.edited = edited;
		this.parent = parent;
		int count = ClientMap.waypoints().all.size();
		if (edited == null) {
			draft = new Waypoint(Component.translatable(MapText.DEFAULT_NAME, count + 1).getString(),
				Waypoints.dimension(Minecraft.getInstance().level), pos, color(count));
		} else {
			draft = new Waypoint(edited.name, edited.dimension, new BlockPos(edited.x, edited.y, edited.z), edited.color);
			draft.hidden = edited.hidden;
			draft.kind = edited.kind;
		}
	}

	private static int color(int index) {
		return AbstractSignRenderer.BRIGHT_TEXT_COLORS.pick(DyeColor.values()[index % DyeColor.values().length]) & 0xFFFFFF;
	}

	private void nextColor() {
		int next = 0;
		for (int i = 0; i < DyeColor.values().length; i++) {
			if (color(i) == draft.color) {
				next = i + 1;
			}
		}
		draft.color = color(next);
	}

	@Override
	protected void init() {
		int x = (width - WIDTH) / 2;
		int y = height / 2 - 60;
		int half = WIDTH / 2 - 2;
		name = field(x, y + 12, MapText.NAME, draft.name);
		position = field(x, y + 48, MapText.POSITION, draft.x + " " + draft.y + " " + draft.z);
		addRenderableWidget(Button.builder(Component.translatable(MapText.COLOR), button -> nextColor()).bounds(x, y + 76, half, 20).build());
		addRenderableWidget(Button.builder(visibility(), button -> {
			draft.hidden = !draft.hidden;
			button.setMessage(visibility());
		}).bounds(x + half + 4, y + 76, half, 20).build());
		addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> save()).bounds(x, y + 100, half, 20).build());
		addRenderableWidget(Button.builder(edited == null ? CommonComponents.GUI_CANCEL : Component.translatable(MapText.DELETE), button -> {
			if (edited != null) {
				ClientMap.waypoints().all.remove(edited);
				ClientMap.waypoints().save();
			}
			onClose();
		}).bounds(x + half + 4, y + 100, half, 20).build());
		setInitialFocus(name);
	}

	private Component visibility() {
		return Component.translatable(MapText.VISIBLE, draft.hidden ? CommonComponents.OPTION_OFF : CommonComponents.OPTION_ON);
	}

	private EditBox field(int x, int y, String label, String value) {
		EditBox box = new EditBox(font, x, y, WIDTH, 18, Component.translatable(label));
		box.setMaxLength(48);
		box.setValue(value);
		return addRenderableWidget(box);
	}

	private void save() {
		String[] parts = position.getValue().strip().split("[ ,]+");
		try {
			if (parts.length != 3) {
				throw new NumberFormatException();
			}
			draft.x = Integer.parseInt(parts[0]);
			draft.y = Integer.parseInt(parts[1]);
			draft.z = Integer.parseInt(parts[2]);
		} catch (NumberFormatException e) {
			position.setTextColor(0xFFE05050);
			return;
		}
		draft.name = name.getValue().strip();
		Waypoints waypoints = ClientMap.waypoints();
		int index = waypoints.all.indexOf(edited);
		if (index < 0) {
			waypoints.all.add(draft);
		} else {
			waypoints.all.set(index, draft);
		}
		waypoints.save();
		onClose();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);
		int x = (width - WIDTH) / 2;
		int y = height / 2 - 60;
		graphics.text(font, name.getMessage(), x, y + 2, 0xFFB8BEC4);
		graphics.text(font, position.getMessage(), x, y + 38, 0xFFB8BEC4);
		MapView.badge(graphics, font, draft, x + WIDTH / 2, y - 12);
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

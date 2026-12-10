package dev.hemicraft.client.map;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.player.AbstractClientPlayer;
import dev.hemicraft.client.ClientConfig;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/** The minimap in the corner and the waypoints in the world. */
final class MinimapHud implements HudElement {
	private static final int MARGIN = 5;
	private static final int FRAME_DARK = 0xFF2B2D30;
	private static final int FRAME = 0xFF8B9096;

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft client = Minecraft.getInstance();
		MapStore store = ClientMap.store();
		if (store == null || client.player == null || client.level == null || client.gui.hud.isHidden()
				|| client.getDebugOverlay().showDebugScreen()) {
			return;
		}
		MapSettings settings = ClientConfig.get().map;
		float partial = delta.getGameTimeDeltaPartialTick(false);
		if (settings.markers) {
			markers(graphics, client);
		}
		if (settings.minimap) {
			minimap(graphics, client, store, settings, client.player.getPosition(partial), client.player.getViewYRot(partial), partial);
		}
	}

	private static void minimap(GuiGraphicsExtractor graphics, Minecraft client, MapStore store, MapSettings settings, Vec3 at, float yaw,
			float partial) {
		int size = Math.clamp(settings.size, 48, Math.max(48, graphics.guiHeight() / 2));
		int left = settings.rightSide ? graphics.guiWidth() - size - MARGIN : MARGIN;
		int top = MARGIN;
		int half = size / 2;
		float facing = (yaw + 180) * Mth.DEG_TO_RAD;
		float turn = settings.rotate ? -facing : 0;
		double reach = half * (settings.rotate ? 1.5 : 1) / settings.zoom;

		// a plain frame: dark line, grey line, dark line
		graphics.fill(left - 3, top - 3, left + size + 3, top + size + 3, FRAME_DARK);
		graphics.fill(left - 2, top - 2, left + size + 2, top + size + 2, FRAME);
		graphics.fill(left - 1, top - 1, left + size + 1, top + size + 1, FRAME_DARK);
		graphics.fill(left, top, left + size, top + size, 0xFF16181B);
		graphics.enableScissor(left, top, left + size, top + size);
		graphics.pose().pushMatrix();
		graphics.pose().translate(left + half, top + half);
		graphics.pose().pushMatrix();
		graphics.pose().rotate(turn);
		if (ClientMap.underground()) {
			MapView.caves(graphics, store, client.level, Mth.floor(at.y), at.x, at.z, settings.zoom, reach, reach);
		} else {
			MapView.layer(graphics, store, MapStore.layer(client.level, MapStore.SURFACE), at.x, at.z, settings.zoom, reach, reach, -1);
		}
		graphics.pose().popMatrix();
		if (settings.machines) {
			machines(graphics, client, at, settings.zoom, turn, half);
		}
		if (settings.radar) {
			radar(graphics, client, settings, at, turn, half, partial);
		}
		MapView.arrow(graphics, settings.rotate ? 0 : facing);
		graphics.pose().popMatrix();
		graphics.disableScissor();

		for (Waypoint waypoint : settings.minimapWaypoints ? ClientMap.waypoints().visible(client.level) : java.util.List.<Waypoint>of()) {
			double[] offset = turned((waypoint.x + 0.5 - at.x) * settings.zoom, (waypoint.z + 0.5 - at.z) * settings.zoom, turn);
			double outside = Math.max(1, Math.max(Math.abs(offset[0]), Math.abs(offset[1])) / (half - 5));
			MapView.badge(graphics, client.font, waypoint, left + half + (int) (offset[0] / outside), top + half + (int) (offset[1] / outside));
		}
		double[] north = turned(0, -half, turn);
		double longest = Math.max(Math.abs(north[0]), Math.abs(north[1])) / half;
		graphics.centeredText(client.font, "N", left + half + (int) (north[0] / longest), top + half + (int) (north[1] / longest) - 4, 0xFFFFD35A);

		int line = top + size + 5;
		if (settings.coordinates) {
			String position = Mth.floor(at.x) + ", " + Mth.floor(at.y) + ", " + Mth.floor(at.z);
			graphics.centeredText(client.font, position, left + half, line, 0xFFFFFFFF);
			line += 10;
		}
		if (settings.biome) {
			Component biome = client.level.getBiome(client.player.blockPosition()).unwrapKey()
				.<Component>map(key -> Component.translatable(key.identifier().toLanguageKey("biome"))).orElse(Component.empty());
			graphics.centeredText(client.font, biome, left + half, line, 0xFFB8BEC4);
			line += 10;
		}
		if (settings.clock) {
			// the game's day starts at 6 in the morning
			long time = (client.level.getOverworldClockTime() + 6000) % 24000;
			String clock = String.format(java.util.Locale.ROOT, "%02d:%02d", time / 1000, time % 1000 * 60 / 1000);
			graphics.centeredText(client.font, clock, left + half, line, 0xFFFFE08A);
		}
	}

	private static double[] turned(double x, double y, float angle) {
		double sin = Math.sin(angle);
		double cos = Math.cos(angle);
		return new double[]{x * cos - y * sin, x * sin + y * cos};
	}

	private static void machines(GuiGraphicsExtractor graphics, Minecraft client, Vec3 at, double zoom, float turn, int half) {
		for (MachineMarks.Mark mark : ClientMap.machines().in(client.level)) {
			if (mark.area != null) {
				graphics.pose().pushMatrix();
				graphics.pose().rotate(turn);
				MachineMarks.area(graphics, (int) Math.round((mark.area[0] - at.x) * zoom), (int) Math.round((mark.area[1] - at.z) * zoom),
					(int) Math.round((mark.area[2] + 1 - at.x) * zoom), (int) Math.round((mark.area[3] + 1 - at.z) * zoom));
				graphics.pose().popMatrix();
			}
			double[] offset = turned((mark.x + 0.5 - at.x) * zoom, (mark.z + 0.5 - at.z) * zoom, turn);
			if (Math.abs(offset[0]) < half + 5 && Math.abs(offset[1]) < half + 5) {
				MachineMarks.icon(graphics, mark, (int) Math.round(offset[0]), (int) Math.round(offset[1]));
			}
		}
	}

	/**
	 * The creatures around, where they are drawn this frame (between ticks, like the player), and between pixels, so that
	 * they glide with the map instead of jumping a pixel at a time.
	 */
	private static void radar(GuiGraphicsExtractor graphics, Minecraft client, MapSettings settings, Vec3 at, float turn, int half, float partial) {
		double zoom = settings.zoom;
		for (Entity entity : client.level.entitiesForRendering()) {
			if (!MapView.shown(entity, client.player, settings)) {
				continue;
			}
			Vec3 pos = entity.getPosition(partial);
			if (Math.abs(pos.y - at.y) > 24 || pos.distanceToSqr(at) * zoom * zoom > 2.2 * half * half + 576 * zoom * zoom) {
				continue;
			}
			double[] offset = turned((pos.x - at.x) * zoom, (pos.z - at.z) * zoom, turn);
			if (Math.abs(offset[0]) > half || Math.abs(offset[1]) > half) {
				continue;
			}
			if (settings.avatars && avatar(graphics, entity, (int) Math.round(offset[0]), (int) Math.round(offset[1]))) {
				continue;
			}
			MapView.dot(graphics, (float) offset[0], (float) offset[1], MapView.dotColor(entity));
		}
	}

	/** A player's face or a creature's spawn egg, 8 pixels across; false if the creature has no egg. */
	private static boolean avatar(GuiGraphicsExtractor graphics, Entity entity, int x, int y) {
		if (entity instanceof AbstractClientPlayer player) {
			graphics.fill(x - 5, y - 5, x + 5, y + 5, 0xFF101010);
			PlayerFaceExtractor.extractRenderState(graphics, player.getSkin(), x - 4, y - 4, 8);
			return true;
		}
		return SpawnEggItem.byId(entity.getType()).map(egg -> {
			graphics.pose().pushMatrix();
			graphics.pose().translate(x, y);
			graphics.pose().scale(0.5F, 0.5F);
			graphics.item(new ItemStack(egg), -8, -8);
			graphics.pose().popMatrix();
			return true;
		}).orElse(false);
	}

	private static void markers(GuiGraphicsExtractor graphics, Minecraft client) {
		Camera camera = client.gameRenderer.mainCamera();
		Matrix4f view = camera.getViewRotationProjectionMatrix(new Matrix4f());
		int width = graphics.guiWidth();
		int height = graphics.guiHeight();
		for (Waypoint waypoint : ClientMap.waypoints().visible(client.level)) {
			Vec3 offset = new Vec3(waypoint.x + 0.5, waypoint.y + 1.5, waypoint.z + 0.5).subtract(camera.position());
			double distance = offset.length();
			if (distance < 4) {
				continue;
			}
			Vec3 near = offset.scale(16 / distance); // inside the clipping planes whatever the distance
			Vector4f point = view.transform(new Vector4f((float) near.x, (float) near.y, (float) near.z, 1));
			if (point.w <= 0.05F) {
				continue;
			}
			int x = Math.round((point.x / point.w + 1) / 2 * width);
			int y = Math.round((1 - point.y / point.w) / 2 * height);
			if (x < 0 || y < 0 || x > width || y > height) {
				continue;
			}
			MapView.badge(graphics, client.font, waypoint, x, y);
			if (ClientConfig.get().map.allDistances || Math.abs(x - width / 2) < 24 && Math.abs(y - height / 2) < 24) {
				graphics.centeredText(client.font, Component.translatable(MapText.DISTANCE, waypoint.name, Math.round(distance)), x, y + 8, 0xFFFFFFFF);
			}
		}
	}
}

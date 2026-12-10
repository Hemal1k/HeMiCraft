package dev.hemicraft.client.map;

import dev.hemicraft.HeMiCraft;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import org.joml.Matrix3x2fStack;

/** Draws a part of a map layer around a block position; shared by the minimap and the map screen. */
final class MapView {
	private static final Identifier ARROW = HeMiCraft.id("map/arrow");
	private static final int ARROW_SIZE = 32;
	private static boolean arrowDrawn;

	private MapView() {
	}

	/** Draws {@code layer} with {@code centerX}/{@code centerZ} at the origin of the pose, {@code reach} blocks each way. */
	static void layer(GuiGraphicsExtractor graphics, MapStore store, String layer, double centerX, double centerZ, double scale,
			double reachX, double reachZ, int tint) {
		Matrix3x2fStack pose = graphics.pose();
		int size = MapRegion.SIZE;
		for (int rx = region(centerX - reachX); rx <= region(centerX + reachX); rx++) {
			for (int rz = region(centerZ - reachZ); rz <= region(centerZ + reachZ); rz++) {
				MapRegion region = store.region(layer, rx * size, rz * size, false);
				if (region == null) {
					continue;
				}
				pose.pushMatrix();
				pose.scale((float) scale);
				pose.translate((float) (rx * (double) size - centerX), (float) (rz * (double) size - centerZ));
				graphics.blit(RenderPipelines.GUI_TEXTURED, region.ready(), 0, 0, 0, 0, size, size, size, size, tint);
				pose.popMatrix();
			}
		}
	}

	private static int region(double block) {
		return (int) Math.floor(block / MapRegion.SIZE);
	}

	/** The cave layer at {@code y} over darker versions of the layers below and above. */
	static void caves(GuiGraphicsExtractor graphics, MapStore store, Level level, int y, double centerX, double centerZ, double scale,
			double reachX, double reachZ) {
		int at = Math.floorDiv(y, MapScanner.CAVE_LAYER);
		for (int other : new int[]{at - 1, at + 1}) {
			layer(graphics, store, MapStore.layer(level, "cave" + other), centerX, centerZ, scale, reachX, reachZ, 0xFF707078);
		}
		layer(graphics, store, MapStore.layer(level, "cave" + at), centerX, centerZ, scale, reachX, reachZ, -1);
	}

	/** Whether the map shows this creature: players, monsters or peaceful creatures, as the settings say. */
	static boolean shown(net.minecraft.world.entity.Entity entity, net.minecraft.world.entity.player.Player self, MapSettings settings) {
		if (entity == self || !(entity instanceof net.minecraft.world.entity.LivingEntity) || entity.isInvisibleTo(self)) {
			return false;
		}
		if (entity instanceof net.minecraft.world.entity.player.Player) {
			return settings.radarPlayers;
		}
		return entity instanceof net.minecraft.world.entity.monster.Enemy ? settings.radarHostile : settings.radarPassive;
	}

	/** White for players, red for monsters, green for the rest. */
	static int dotColor(net.minecraft.world.entity.Entity entity) {
		return entity instanceof net.minecraft.world.entity.player.Player ? 0xFFFFFFFF
			: entity instanceof net.minecraft.world.entity.monster.Enemy ? 0xFFE84A4A : 0xFF72D672;
	}

	/**
	 * A creature's dot centred on x/y, which may fall between pixels so that it moves as smoothly as the map under it: two
	 * pixels of colour in a thin, soft outline.
	 */
	static void dot(GuiGraphicsExtractor graphics, float x, float y, int color) {
		Matrix3x2fStack pose = graphics.pose();
		pose.pushMatrix();
		pose.translate(x, y);
		pose.scale(0.5F);
		graphics.fill(-3, -3, 3, 3, 0x90101010);
		graphics.fill(-2, -2, 2, 2, color);
		pose.popMatrix();
	}

	/** The player's arrow at the pose origin; it points along {@code angle} (radians clockwise from up). */
	static void arrow(GuiGraphicsExtractor graphics, float angle) {
		if (!arrowDrawn) {
			arrowDrawn = true;
			Minecraft.getInstance().getTextureManager().register(ARROW, arrowTexture());
		}
		Matrix3x2fStack pose = graphics.pose();
		pose.pushMatrix();
		pose.rotate(angle);
		pose.scale(0.26F);
		graphics.blit(RenderPipelines.GUI_TEXTURED, ARROW, -ARROW_SIZE / 2, -ARROW_SIZE / 2, 0, 0, ARROW_SIZE, ARROW_SIZE, ARROW_SIZE, ARROW_SIZE, -1);
		pose.popMatrix();
	}

	private static DynamicTexture arrowTexture() {
		DynamicTexture texture = new DynamicTexture(ARROW::toString, ARROW_SIZE, ARROW_SIZE, true);
		int middle = ARROW_SIZE / 2;
		for (int row = -9; row < 8; row++) {
			int edge = (row + 10) / 2 + 1;
			int half = (row + 9) / 2;
			int notch = Math.max(0, row - 3);
			for (int x = -edge; x < edge; x++) {
				int out = x < 0 ? -x - 1 : x;
				boolean inside = row > -9 && row < 7 && out < half && out >= notch;
				texture.getPixels().setPixel(middle + x, middle + row, inside ? 0xFFF2F2F2 : 0xFF101010);
			}
		}
		texture.upload();
		return texture;
	}

	/** A waypoint badge with its initial, centred on x/y. */
	static void badge(GuiGraphicsExtractor graphics, Font font, Waypoint waypoint, int x, int y) {
		graphics.fill(x - 5, y - 5, x + 6, y + 6, 0xFF101010);
		graphics.fill(x - 4, y - 4, x + 5, y + 5, 0xFF000000 | waypoint.color);
		int luminance = (waypoint.color >> 16 & 255) * 3 + (waypoint.color >> 8 & 255) * 6 + (waypoint.color & 255);
		String initial = waypoint.initial();
		graphics.text(font, initial, x + 1 - font.width(initial) / 2, y - 3, luminance > 1400 ? 0xFF101010 : 0xFFFFFFFF, false);
	}
}

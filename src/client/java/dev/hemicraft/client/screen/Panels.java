package dev.hemicraft.client.screen;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Parts of windows of any size, put together from the windows of the game (ADR-0049). Every resource pack that changes
 * those also changes the windows of the mod.
 */
public final class Panels {
	private static final Identifier DISPENSER = Identifier.withDefaultNamespace("textures/gui/container/dispenser.png");
	private static final Identifier FURNACE = Identifier.withDefaultNamespace("textures/gui/container/furnace.png");
	private static final Identifier ARROW = Identifier.withDefaultNamespace("container/furnace/burn_progress");
	private static final Identifier FLAME = Identifier.withDefaultNamespace("container/furnace/lit_progress");
	private static final Identifier BUTTON = Identifier.withDefaultNamespace("widget/button");
	private static final Identifier BUTTON_HIGHLIGHTED = Identifier.withDefaultNamespace("widget/button_highlighted");

	// the dispenser's window: free of slots above 16 and, between 16 and 70, left of 61
	private static final int WIDTH = 176;
	private static final int HEIGHT = 166;
	private static final int TITLE = 16;
	private static final int EDGE = 7;
	private static final int FREE = 54;

	private Panels() {
	}

	public static void panel(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
		int bottom = Math.min(EDGE, height / 2);
		int title = Math.min(TITLE, height - bottom);
		row(graphics, x, y, width, 0, title);
		for (int done = title; done < height - bottom; done += FREE) {
			int part = Math.min(FREE, height - bottom - done);
			int right = Math.min(EDGE, width / 2);
			int left = Math.min(EDGE, width - right);
			part(graphics, DISPENSER, x, y + done, 0, TITLE, left, part);
			part(graphics, DISPENSER, x + width - right, y + done, WIDTH - right, TITLE, right, part);
			for (int across = left; across < width - right; across += FREE) {
				part(graphics, DISPENSER, x + across, y + done, EDGE, TITLE, Math.min(FREE, width - right - across), part);
			}
		}
		row(graphics, x, y + height - bottom, width, HEIGHT - bottom, bottom);
	}

	/** The upper or lower edge; what is in its middle stays there. */
	private static void row(GuiGraphicsExtractor graphics, int x, int y, int width, int v, int height) {
		int left = width > WIDTH ? (WIDTH - FREE) / 2 : width / 2;
		int right = width > WIDTH ? left : width - left;
		part(graphics, DISPENSER, x, y, 0, v, left, height);
		part(graphics, DISPENSER, x + width - right, y, WIDTH - right, v, right, height);
		if (width > WIDTH) {
			int middle = (width - FREE) / 2;
			for (int across = left; across < width - right; across += FREE) {
				part(graphics, DISPENSER, x + across, y, EDGE, v, Math.min(FREE, width - right - across), height);
			}
			part(graphics, DISPENSER, x + middle, y, left, v, FREE, height);
		}
	}

	public static void slot(GuiGraphicsExtractor graphics, int x, int y) {
		sunken(graphics, x, y, 18, 18);
	}

	/** A slot of any size. */
	public static void sunken(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
		int u = 61;
		int v = 16;
		int side = Math.min(3, Math.min(width, height) / 2);
		int far = 18 - side;
		int across = width - 2 * side;
		int down = height - 2 * side;
		part(graphics, DISPENSER, x, y, u, v, side, side);
		part(graphics, DISPENSER, x + width - side, y, u + far, v, side, side);
		part(graphics, DISPENSER, x, y + height - side, u, v + far, side, side);
		part(graphics, DISPENSER, x + width - side, y + height - side, u + far, v + far, side, side);
		stretched(graphics, x + side, y, u + side, v, across, side, 12, side);
		stretched(graphics, x + side, y + height - side, u + side, v + far, across, side, 12, side);
		stretched(graphics, x, y + side, u, v + side, side, down, side, 12);
		stretched(graphics, x + width - side, y + side, u + far, v + side, side, down, side, 12);
		stretched(graphics, x + side, y + side, u + side, v + side, across, down, 12, 12);
	}

	/** An arrow 22 wide and 16 high. */
	public static void arrow(GuiGraphicsExtractor graphics, int x, int y, int promille) {
		part(graphics, FURNACE, x, y, 80, 35, 22, 16);
		int width = Mth.ceil(24 * Math.clamp(promille, 0, 1000) / 1000.0);
		if (width > 0) {
			graphics.blitSprite(RenderPipelines.GUI_TEXTURED, ARROW, 24, 16, 0, 0, x - 1, y - 1, width, 16);
		}
	}

	/** Flames 14 by 14 that burn down. */
	public static void flame(GuiGraphicsExtractor graphics, int x, int y, int promille) {
		part(graphics, FURNACE, x, y, 56, 36, 14, 14);
		int height = Mth.ceil(14 * Math.clamp(promille, 0, 1000) / 1000.0);
		if (height > 0) {
			graphics.blitSprite(RenderPipelines.GUI_TEXTURED, FLAME, 14, 14, 0, 14 - height, x, y + 14 - height, 14, height);
		}
	}

	public static void button(GuiGraphicsExtractor graphics, int x, int y, int size, boolean hovered) {
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, hovered ? BUTTON_HIGHLIGHTED : BUTTON, x, y, size, size);
	}

	/** A lit bar with a darker line every few pixels, counted from the end the bar starts at. */
	static void bar(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int color, int step, boolean upright) {
		if (x1 <= x0 || y1 <= y0) {
			return;
		}
		graphics.fill(x0, y0, x1, y1, color);
		if (upright) {
			for (int y = y1 - step; y >= y0; y -= step) {
				graphics.fill(x0, y, x1, y + 1, darker(color));
			}
		} else {
			for (int x = x0 + step - 1; x < x1; x += step) {
				graphics.fill(x, y0, x + 1, y1, darker(color));
			}
		}
	}

	private static int darker(int color) {
		return 0xFF000000 | (color >> 1 & 0x7F7F7F) + (color >> 2 & 0x3F3F3F);
	}

	private static void part(GuiGraphicsExtractor graphics, Identifier texture, int x, int y, int u, int v, int width, int height) {
		graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, u, v, width, height, 256, 256);
	}

	private static void stretched(GuiGraphicsExtractor graphics, int x, int y, int u, int v, int width, int height, int sourceWidth, int sourceHeight) {
		if (width > 0 && height > 0) {
			graphics.blit(RenderPipelines.GUI_TEXTURED, DISPENSER, x, y, u, v, width, height, sourceWidth, sourceHeight, 256, 256);
		}
	}
}

package dev.hemicraft.client.screen;

import dev.hemicraft.energy.EnergyText;
import dev.hemicraft.energy.monitor.EnergyHistory;
import dev.hemicraft.energy.monitor.EnergyMonitorMenu;
import dev.hemicraft.energy.monitor.EnergyReading;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Production and consumption of a grid over time, and below them how full its storage blocks are. */
public final class EnergyMonitorScreen extends AbstractContainerScreen<EnergyMonitorMenu> {
	public static final String TEXT = "gui.hemicraft.energy_monitor.";
	private static final int INK = 0xFF404040;
	private static final int SCREEN = 0xFF191919;
	private static final int GRID = 0xFF383838;
	private static final int SCREEN_INK = 0xFFB0B0B0;
	private static final int PRODUCED = 0xFF338CED;
	private static final int CONSUMED = 0xFFE76624;
	private static final int STORED = 0xFF00A888;
	/** Pixels between two values. */
	private static final int STEP = 2;
	private static final int LEFT = 9;
	private static final int PLOT_WIDTH = (EnergyHistory.LENGTH - 1) * STEP + 1;
	private static final int RATES_Y = 41;
	private static final int RATES_HEIGHT = 56;
	private static final int STORED_Y = 127;
	private static final int STORED_HEIGHT = 28;

	private boolean hours;

	public EnergyMonitorScreen(EnergyMonitorMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, PLOT_WIDTH + 2 * LEFT, 164);
	}

	@Override
	protected void init() {
		super.init();
		addRenderableWidget(Button.builder(spanText(), button -> {
			hours = !hours;
			button.setMessage(spanText());
		}).bounds(leftPos + imageWidth - 68, topPos + 5, 60, 14).build());
	}

	private Component spanText() {
		return Component.translatable(TEXT + (hours ? "hours" : "minutes"));
	}

	private int[] values() {
		return hours ? menu.reading.minutes() : menu.reading.seconds();
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics) {
		int mouseX = graphics.mouseX();
		int mouseY = graphics.mouseY();
		super.extractBackground(graphics);
		Panels.panel(graphics, leftPos, topPos, imageWidth, imageHeight);
		plot(graphics, RATES_Y, RATES_HEIGHT);
		plot(graphics, STORED_Y, STORED_HEIGHT);
		int[] values = values();
		int top = scale(values);
		line(graphics, values, 1, top, CONSUMED);
		line(graphics, values, 0, top, PRODUCED);
		if (menu.reading.capacity() > 0) {
			area(graphics, values);
		}
		graphics.text(font, EnergyText.rate(top), leftPos + LEFT + 2, topPos + RATES_Y + 2, SCREEN_INK, false);
		int at = hovered(mouseX, mouseY);
		if (at >= 0) {
			int x = x(values, at);
			graphics.fill(x, topPos + RATES_Y, x + 1, topPos + RATES_Y + RATES_HEIGHT, SCREEN_INK);
			graphics.fill(x, topPos + STORED_Y, x + 1, topPos + STORED_Y + STORED_HEIGHT, SCREEN_INK);
		}
	}

	private void plot(GuiGraphicsExtractor graphics, int y, int height) {
		int left = leftPos + LEFT;
		Panels.sunken(graphics, left - 1, topPos + y - 1, PLOT_WIDTH + 2, height + 2);
		graphics.fill(left, topPos + y, left + PLOT_WIDTH, topPos + y + height, SCREEN);
		graphics.fill(left, topPos + y + height / 2, left + PLOT_WIDTH, topPos + y + height / 2 + 1, GRID);
	}

	/** The end of the scale in tenths of EU/t: 1, 2 or 5 and zeros. */
	private static int scale(int[] values) {
		int most = 0;
		for (int i = 0; i < values.length; i++) {
			most = i % EnergyHistory.SERIES == 2 ? most : Math.max(most, values[i]);
		}
		long end = 10;
		for (int step = 0; end < most; step++) {
			end = step % 3 == 1 ? end / 2 * 5 : end * 2;
		}
		return (int) Math.min(Integer.MAX_VALUE, end);
	}

	/** The newest value is at the right edge. */
	private int x(int[] values, int index) {
		return leftPos + LEFT + PLOT_WIDTH - 1 - (values.length / EnergyHistory.SERIES - 1 - index) * STEP;
	}

	private static int height(int value, int top, int height) {
		return (int) ((long) value * (height - 2) / Math.max(1, top));
	}

	private void line(GuiGraphicsExtractor graphics, int[] values, int series, int top, int color) {
		int bottom = topPos + RATES_Y + RATES_HEIGHT - 1;
		for (int i = 1; i < values.length / EnergyHistory.SERIES; i++) {
			int before = bottom - height(values[(i - 1) * EnergyHistory.SERIES + series], top, RATES_HEIGHT);
			int now = bottom - height(values[i * EnergyHistory.SERIES + series], top, RATES_HEIGHT);
			int x = x(values, i);
			graphics.fill(x - STEP, before, x, before + 1, color);
			graphics.fill(x, Math.min(before, now), x + 1, Math.max(before, now) + 1, color);
		}
	}

	private void area(GuiGraphicsExtractor graphics, int[] values) {
		int bottom = topPos + STORED_Y + STORED_HEIGHT;
		for (int i = 0; i < values.length / EnergyHistory.SERIES; i++) {
			int top = bottom - 1 - height(values[i * EnergyHistory.SERIES + 2], 1000, STORED_HEIGHT);
			int x = x(values, i);
			int from = Math.max(x - STEP + 1, leftPos + LEFT);
			graphics.fill(from, top, x + 1, bottom, STORED & 0x60FFFFFF);
			graphics.fill(from, top, x + 1, top + 1, STORED);
		}
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics) {
		graphics.text(font, title, titleLabelX, titleLabelY, INK, false);
		EnergyReading reading = menu.reading;
		int[] values = reading.seconds();
		if (!reading.connected()) {
			graphics.text(font, Component.translatable(TEXT + "alone"), LEFT, 26, INK, false);
		} else if (values.length > 0) {
			int last = values.length - EnergyHistory.SERIES;
			legend(graphics, LEFT, PRODUCED, Component.translatable(TEXT + "produced", EnergyText.rate(values[last])));
			legend(graphics, LEFT + PLOT_WIDTH / 2, CONSUMED, Component.translatable(TEXT + "consumed", EnergyText.rate(values[last + 1])));
			if (reading.capacity() == 0) {
				graphics.text(font, Component.translatable(TEXT + "no_storage"), LEFT, 104, INK, false);
			} else {
				graphics.text(font, Component.translatable(EnergyText.STORED_OF, EnergyText.number(reading.stored()), EnergyText.number(reading.capacity())),
					LEFT, 104, INK, false);
				graphics.text(font, forecast(reading), LEFT, 115, INK, false);
			}
		}
	}

	private void legend(GuiGraphicsExtractor graphics, int x, int color, Component text) {
		graphics.fill(x, 27, x + 6, 33, color);
		graphics.text(font, text, x + 9, 26, INK, false);
	}

	/** How long until the storage blocks are full or empty, if it goes on as in the last minute. */
	private static Component forecast(EnergyReading reading) {
		int[] values = reading.seconds();
		int count = Math.min(60, values.length / EnergyHistory.SERIES);
		long tenths = 0;
		for (int i = values.length - count * EnergyHistory.SERIES; i < values.length; i += EnergyHistory.SERIES) {
			tenths += values[i] - values[i + 1];
		}
		double perSecond = tenths * 2.0 / count;
		long left = perSecond > 0 ? reading.capacity() - reading.stored() : reading.stored();
		if (Math.abs(perSecond) < 1 || left == 0) {
			return Component.translatable(TEXT + "steady");
		}
		return Component.translatable(TEXT + (perSecond > 0 ? "full" : "empty"), time((long) (left / Math.abs(perSecond))));
	}

	private static Component time(long seconds) {
		if (seconds < 120) {
			return Component.translatable(TEXT + "time.seconds", seconds);
		}
		return seconds < 7200 ? Component.translatable(TEXT + "time.minutes", seconds / 60)
			: Component.translatable(TEXT + "time.hours", EnergyText.number(seconds / 3600));
	}

	private int hovered(int mouseX, int mouseY) {
		boolean inside = isHovering(LEFT, RATES_Y, PLOT_WIDTH, RATES_HEIGHT, mouseX, mouseY)
			|| isHovering(LEFT, STORED_Y, PLOT_WIDTH, STORED_HEIGHT, mouseX, mouseY);
		int count = values().length / EnergyHistory.SERIES;
		int index = count - 1 - (leftPos + LEFT + PLOT_WIDTH - 1 - mouseX + STEP / 2) / STEP;
		return inside && index >= 0 && index < count ? index : -1;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);
		extractExtraTooltips(graphics, graphics.mouseX(), graphics.mouseY());
	}

	/** Tooltips of this screen's own areas, drawn after the rest. */
	private void extractExtraTooltips(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		int at = hovered(mouseX, mouseY);
		if (at < 0) {
			return;
		}
		int[] values = values();
		int from = at * EnergyHistory.SERIES;
		int ago = values.length / EnergyHistory.SERIES - 1 - at;
		graphics.setComponentTooltipForNextFrame(font, List.of(
			Component.translatable(TEXT + "ago", Component.translatable(TEXT + (hours ? "time.minutes" : "time.seconds"), ago)),
			Component.translatable(TEXT + "produced", EnergyText.rate(values[from])),
			Component.translatable(TEXT + "consumed", EnergyText.rate(values[from + 1])),
			Component.translatable(TEXT + "stored", values[from + 2] / 10)), mouseX, mouseY);
	}
}

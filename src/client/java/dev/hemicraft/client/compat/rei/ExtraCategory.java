package dev.hemicraft.client.compat.rei;

import dev.hemicraft.client.compat.ExtraRecipeViews;
import java.util.ArrayList;
import java.util.List;
import me.shedaniel.math.Point;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.gui.Renderer;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import me.shedaniel.rei.api.client.registry.display.DisplayCategory;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.util.EntryStacks;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Up to two inputs, an arrow and up to one output, with a note below; the same as in JEI. */
record ExtraCategory(ExtraRecipeViews.Category category) implements DisplayCategory<ExtraDisplay> {
	@Override
	public CategoryIdentifier<? extends ExtraDisplay> getCategoryIdentifier() {
		return ExtraDisplay.category(category);
	}

	@Override
	public Component getTitle() {
		return category.title();
	}

	@Override
	public Renderer getIcon() {
		return EntryStacks.of(category.machine());
	}

	@Override
	public int getDisplayHeight() {
		return 56;
	}

	@Override
	public List<Widget> setupDisplay(ExtraDisplay display, Rectangle bounds) {
		List<Widget> widgets = new ArrayList<>();
		widgets.add(Widgets.createRecipeBase(bounds));
		List<EntryIngredient> outputs = display.getOutputEntries();
		int x = bounds.getCenterX() - 9 * display.getInputEntries().size() - (outputs.isEmpty() ? 0 : 26);
		int y = bounds.y + 7;
		for (EntryIngredient input : display.getInputEntries()) {
			widgets.add(Widgets.createSlot(new Point(x, y)).entries(input).markInput());
			x += 18;
		}
		if (!outputs.isEmpty()) {
			widgets.add(Widgets.createArrow(new Point(x + 5, y - 1)));
			widgets.add(Widgets.createResultSlotBackground(new Point(x + 40, y)));
			widgets.add(Widgets.createSlot(new Point(x + 40, y)).entries(outputs.getFirst()).disableBackground().markOutput());
		}
		int line = y + 22;
		for (FormattedCharSequence text : Minecraft.getInstance().font.split(display.view().note(), bounds.width - 10)) {
			widgets.add(Widgets.createLabel(new Point(bounds.getCenterX(), line), Component.literal(plain(text))).noShadow().color(0xFF404040, 0xFFBBBBBB));
			line += 10;
		}
		return widgets;
	}

	private static String plain(FormattedCharSequence text) {
		StringBuilder builder = new StringBuilder();
		text.accept((index, style, codePoint) -> {
			builder.appendCodePoint(codePoint);
			return true;
		});
		return builder.toString();
	}
}

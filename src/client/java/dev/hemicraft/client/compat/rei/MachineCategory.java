package dev.hemicraft.client.compat.rei;

import dev.hemicraft.client.compat.MachineRecipeViews;
import dev.hemicraft.compat.rei.MachineDisplay;
import dev.hemicraft.machine.recipe.MachineRecipeKind;
import dev.hemicraft.processing.RecipeMachineBlockEntity;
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
import net.minecraft.network.chat.Component;

/** Input, animated arrow, output and optional secondary output, with energy and time below. */
final class MachineCategory implements DisplayCategory<MachineDisplay> {
	private final MachineRecipeKind kind;

	MachineCategory(MachineRecipeKind kind) {
		this.kind = kind;
	}

	@Override
	public CategoryIdentifier<? extends MachineDisplay> getCategoryIdentifier() {
		return MachineDisplay.CATEGORIES.get(kind);
	}

	@Override
	public Component getTitle() {
		return MachineRecipeViews.title(kind);
	}

	@Override
	public Renderer getIcon() {
		return EntryStacks.of(MachineRecipeViews.machine(kind));
	}

	@Override
	public int getDisplayHeight() {
		return 48;
	}

	@Override
	public List<Widget> setupDisplay(MachineDisplay display, Rectangle bounds) {
		List<Widget> widgets = new ArrayList<>();
		widgets.add(Widgets.createRecipeBase(bounds));
		int x = bounds.getCenterX() - 52;
		int y = bounds.y + 8;
		widgets.add(Widgets.createSlot(new Point(x, y)).entries(display.getInputEntries().getFirst()).markInput());
		widgets.add(Widgets.createArrow(new Point(x + 24, y - 1)).animationDurationTicks(kind.ticks()));
		widgets.add(Widgets.createResultSlotBackground(new Point(x + 61, y)));
		widgets.add(Widgets.createSlot(new Point(x + 61, y)).entries(display.getOutputEntries().getFirst()).disableBackground().markOutput());
		if (display.getOutputEntries().size() > 1) {
			EntryIngredient secondary = display.getOutputEntries().get(1);
			Component chance = MachineRecipeViews.chance(display.chance());
			widgets.add(Widgets.createSlot(new Point(x + 89, y))
				.entries(secondary.map(stack -> stack.copy().tooltip(chance))).markOutput());
		}
		widgets.add(Widgets.createLabel(new Point(bounds.getCenterX(), y + 22), MachineRecipeViews.energy(kind)).noShadow().color(0xFF404040, 0xFFBBBBBB));
		return widgets;
	}
}

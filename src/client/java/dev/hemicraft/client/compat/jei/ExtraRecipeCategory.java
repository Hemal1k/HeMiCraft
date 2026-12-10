package dev.hemicraft.client.compat.jei;

import dev.hemicraft.client.compat.ExtraRecipeViews;
import dev.hemicraft.client.compat.ExtraRecipeViews.Slot;
import dev.hemicraft.client.compat.ExtraRecipeViews.View;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;

/** Up to two inputs, an arrow and up to one output, with a line of text below (ADR-0035). */
final class ExtraRecipeCategory extends AbstractRecipeCategory<View> {
	private static final int WIDTH = 120;

	ExtraRecipeCategory(IRecipeType<View> type, ExtraRecipeViews.Category category, IGuiHelper gui) {
		super(type, category.title(), gui.createDrawableItemLike(category.machine()), WIDTH, 48);
	}

	@Override
	public void setRecipe(IRecipeLayoutBuilder builder, View view, IFocusGroup focuses) {
		int x = 1;
		for (Slot slot : view.inputs()) {
			fill(builder.addSlot(RecipeIngredientRole.INPUT, x, 5).setStandardSlotBackground(), slot);
			x += 18;
		}
		int out = arrowX(view) + 30;
		for (Slot slot : view.outputs()) {
			fill(builder.addSlot(RecipeIngredientRole.OUTPUT, out, 5).setOutputSlotBackground(), slot);
			out += 26;
		}
	}

	private static void fill(IRecipeSlotBuilder builder, Slot slot) {
		if (slot.fluid() != null) {
			builder.setFluidRenderer(slot.droplets(), false, 16, 16).add(slot.fluid(), slot.droplets());
		} else {
			builder.addItemStacks(slot.items());
		}
		if (slot.tooltip() != null) {
			builder.addRichTooltipCallback((view, tooltip) -> tooltip.add(slot.tooltip()));
		}
	}

	private static int arrowX(View view) {
		return 1 + 18 * view.inputs().size() + 6;
	}

	@Override
	public void createRecipeExtras(IRecipeExtrasBuilder builder, View view, IFocusGroup focuses) {
		if (!view.outputs().isEmpty()) {
			builder.addRecipeArrowWidget().setPosition(arrowX(view), 5);
		}
		builder.addText(view.note(), WIDTH, 20).setPosition(0, 26);
	}
}

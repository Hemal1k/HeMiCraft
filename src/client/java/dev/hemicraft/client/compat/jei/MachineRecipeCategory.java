package dev.hemicraft.client.compat.jei;

import dev.hemicraft.client.compat.MachineRecipeViews;
import dev.hemicraft.machine.recipe.MachineRecipe;
import dev.hemicraft.machine.recipe.MachineRecipeKind;
import dev.hemicraft.processing.RecipeMachineBlockEntity;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeHolderType;
import net.minecraft.world.item.crafting.RecipeHolder;

/** Input, animated arrow, output and optional secondary output, with energy and time below. */
final class MachineRecipeCategory extends AbstractRecipeCategory<RecipeHolder<MachineRecipe>> {
	MachineRecipeCategory(IRecipeHolderType<MachineRecipe> type, MachineRecipeKind kind, IGuiHelper gui) {
		super(type, MachineRecipeViews.title(kind), gui.createDrawableItemLike(MachineRecipeViews.machine(kind)), 116, 38);
	}

	@Override
	public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<MachineRecipe> holder, IFocusGroup focuses) {
		MachineRecipe recipe = holder.value();
		builder.addInputSlot(1, 5).setStandardSlotBackground().addItemStacks(MachineRecipeViews.inputs(recipe));
		builder.addOutputSlot(61, 5).setOutputSlotBackground().add(recipe.result());
		recipe.secondary().ifPresent(secondary -> builder.addOutputSlot(91, 5).setOutputSlotBackground().add(secondary.item())
			.addRichTooltipCallback((view, tooltip) -> tooltip.add(MachineRecipeViews.chance(secondary.chance()))));
	}

	@Override
	public void createRecipeExtras(IRecipeExtrasBuilder builder, RecipeHolder<MachineRecipe> holder, IFocusGroup focuses) {
		builder.addAnimatedRecipeArrowWidget(holder.value().kind().ticks()).setPosition(26, 5);
		builder.addText(MachineRecipeViews.energy(holder.value().kind()), 116, 10).setPosition(0, 28);
	}
}

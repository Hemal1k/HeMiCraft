package dev.hemicraft.client.guide;

import dev.hemicraft.client.compat.ExtraRecipeViews;
import dev.hemicraft.client.compat.MachineRecipeViews;
import dev.hemicraft.machine.recipe.MachineRecipe;
import dev.hemicraft.machine.recipe.MachineRecipeKind;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.display.FurnaceRecipeDisplay;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.minecraft.world.item.crafting.display.SmithingRecipeDisplay;
import net.minecraft.world.item.crafting.display.StonecutterRecipeDisplay;
import net.minecraft.core.registries.BuiltInRegistries;

/** Every recipe the manual can show, in one form: what goes in, where, and what comes out. Needs no recipe viewer. */
final class RecipeIndex {
	/** One slot; several stacks mean that any of them will do. */
	record Entry(Component title, ItemStack station, int columns, List<List<ItemStack>> inputs, List<List<ItemStack>> outputs, Component note) {
		boolean makes(ItemStack item) {
			return contains(outputs, item);
		}

		boolean uses(ItemStack item) {
			return contains(inputs, item) || station.is(item.getItem()) || station.is(Items.FURNACE) && MachineRecipeViews.smelts(item.getItem());
		}

		private static boolean contains(List<List<ItemStack>> slots, ItemStack item) {
			return slots.stream().anyMatch(slot -> slot.stream().anyMatch(stack -> stack.is(item.getItem())));
		}

		int rows() {
			return Math.max(1, Math.max((inputs.size() + columns - 1) / columns, outputs.size()));
		}
	}

	private final List<Entry> entries = new ArrayList<>();

	RecipeIndex(Minecraft minecraft) {
		if (minecraft.level == null) {
			return;
		}
		ContextMap context = SlotDisplayContext.fromLevel(minecraft.level);
		for (RecipeHolder<?> holder : minecraft.level.recipeAccess().getSynchronizedRecipes().recipes()) {
			if (!(holder.value() instanceof MachineRecipe)) {
				holder.value().display().forEach(display -> add(display, context));
			}
		}
		for (MachineRecipeKind kind : MachineRecipeKind.values()) {
			for (RecipeHolder<MachineRecipe> holder : MachineRecipeViews.recipes(kind)) {
				MachineRecipe recipe = holder.value();
				List<List<ItemStack>> outputs = new ArrayList<>();
				outputs.add(List.of(recipe.result().create()));
				recipe.secondary().ifPresent(extra -> outputs.add(List.of(extra.item().create())));
				entries.add(new Entry(MachineRecipeViews.title(kind), new ItemStack(MachineRecipeViews.machine(kind)), 1,
					List.of(MachineRecipeViews.inputs(recipe)), outputs, MachineRecipeViews.energy(kind)));
			}
		}
		for (ExtraRecipeViews.Category category : ExtraRecipeViews.Category.values()) {
			for (ExtraRecipeViews.View view : ExtraRecipeViews.views(category)) {
				entries.add(new Entry(category.title(), new ItemStack(category.machine()), 2, slots(view.inputs()), slots(view.outputs()), view.note()));
			}
		}
		ExtraRecipeViews.infoPages().forEach((item, key) -> entries.add(new Entry(CommonComponents.EMPTY, ItemStack.EMPTY, 1, List.of(),
			List.of(List.of(new ItemStack(item))), Component.translatable(key))));
	}

	private static List<List<ItemStack>> slots(List<ExtraRecipeViews.Slot> slots) {
		return slots.stream().map(slot -> slot.fluid() == null ? slot.items() : List.of(new ItemStack(BuiltInRegistries.ITEM.getValueOrThrow(slot.fluid().getBucket())))).toList();
	}

	private void add(RecipeDisplay display, ContextMap context) {
		List<SlotDisplay> inputs;
		int columns = 3;
		Component note = CommonComponents.EMPTY;
		switch (display) {
			case ShapedCraftingRecipeDisplay shaped -> {
				inputs = shaped.ingredients();
				columns = shaped.width();
			}
			case ShapelessCraftingRecipeDisplay shapeless -> inputs = shapeless.ingredients();
			case FurnaceRecipeDisplay furnace -> {
				inputs = List.of(furnace.ingredient());
				note = Component.translatable(RecipeScreen.SECONDS, furnace.duration() / 20);
			}
			case StonecutterRecipeDisplay cutter -> inputs = List.of(cutter.input());
			case SmithingRecipeDisplay smithing -> inputs = List.of(smithing.template(), smithing.base(), smithing.addition());
			default -> {
				return;
			}
		}
		ItemStack station = display.craftingStation().resolveForFirstStack(context);
		List<ItemStack> result = display.result().resolveForStacks(context);
		if (!result.isEmpty()) {
			entries.add(new Entry(station.getHoverName(), station, columns, inputs.stream().map(slot -> slot.resolveForStacks(context)).toList(),
				List.of(result), note));
		}
	}

	List<Entry> all() {
		return entries;
	}

	/** Recipes for an item, or the ones it is needed for. */
	List<Entry> find(ItemStack item, boolean uses) {
		return entries.stream().filter(entry -> uses ? entry.uses(item) : entry.makes(item)).toList();
	}
}

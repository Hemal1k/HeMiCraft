package dev.hemicraft.gametest;

import dev.hemicraft.HeMiCraft;
import dev.hemicraft.machine.recipe.MachineRecipe;
import dev.hemicraft.processing.ProcessingContent;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;

/**
 * Every item of the mod can be made from what the world offers, in some order: no recipe needs an item that only
 * comes out of a machine which itself needs that item.
 */
public final class ProgressionGameTest {
	@GameTest
	public void everythingCanBeMade(GameTestHelper helper) {
		Set<Item> have = new HashSet<>();
		for (Item item : BuiltInRegistries.ITEM) {
			if (BuiltInRegistries.ITEM.getKey(item).getNamespace().equals("minecraft")) {
				have.add(item);
			}
		}
		have.addAll(Progression.world());
		ContextMap context = SlotDisplayContext.fromLevel(helper.getLevel());
		List<RecipeHolder<?>> recipes = new ArrayList<>(helper.getLevel().getServer().getRecipeManager().getRecipes());
		boolean changed = true;
		while (changed) {
			changed = false;
			for (RecipeHolder<?> holder : recipes) {
				Recipe<?> recipe = holder.value();
				if (recipe.placementInfo().isImpossibleToPlace() || !recipe.placementInfo().ingredients().stream().allMatch(i -> any(i, have))) {
					continue;
				}
				List<Item> results = new ArrayList<>();
				if (recipe instanceof MachineRecipe machine) {
					if (!have.contains(ProcessingContent.RECIPE_MACHINES.get(machine.kind()).block().asItem()) || !have.contains(dev.hemicraft.energy.EnergyContent.GENERATOR.block().asItem())) {
						continue;
					}
					results.add(machine.result().item().value());
					machine.secondary().ifPresent(secondary -> results.add(secondary.item().item().value()));
				} else {
					for (RecipeDisplay display : recipe.display()) {
						display.result().resolveForStacks(context).forEach(stack -> results.add(stack.getItem()));
					}
				}
				for (Item result : results) {
					changed |= have.add(result);
				}
			}
			for (Progression.Source source : Progression.sources()) {
				if (have.containsAll(source.needs())) {
					changed |= have.addAll(source.gives());
				}
			}
		}
		Set<String> missing = new TreeSet<>();
		for (Item item : BuiltInRegistries.ITEM) {
			if (BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(HeMiCraft.MOD_ID) && !have.contains(item) && !Progression.unobtainable().contains(item)) {
				missing.add(BuiltInRegistries.ITEM.getKey(item).getPath());
			}
		}
		helper.assertTrue(missing.isEmpty(), Component.literal("cannot be made: " + missing));
		helper.succeed();
	}

	private static boolean any(Ingredient ingredient, Set<Item> have) {
		return ingredient.items().map(Holder::value).anyMatch(have::contains);
	}
}

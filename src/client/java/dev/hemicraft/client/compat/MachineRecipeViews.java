package dev.hemicraft.client.compat;

import dev.hemicraft.machine.MachineText;
import dev.hemicraft.machine.recipe.MachineRecipe;
import dev.hemicraft.machine.recipe.MachineRecipeKind;
import dev.hemicraft.processing.ProcessingContent;
import dev.hemicraft.processing.RecipeMachineBlockEntity;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;

/** Recipe-viewer-neutral helpers shared by the JEI and REI plugins. */
public final class MachineRecipeViews {
	private MachineRecipeViews() {
	}

	/** Machine recipes of one kind as synchronised to this client (empty before joining a world). */
	public static List<RecipeHolder<MachineRecipe>> recipes(MachineRecipeKind kind) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.level == null) {
			return List.of();
		}
		return List.copyOf(minecraft.level.recipeAccess().getSynchronizedRecipes().getAllOfType(kind.type()));
	}

	/** Every item the ingredient accepts, with the stack size the recipe consumes. */
	@SuppressWarnings("deprecation") // Ingredient.items() is the only way to list the accepted items
	public static List<ItemStack> inputs(MachineRecipe recipe) {
		return recipe.ingredient().items().map(item -> new ItemStack(item, recipe.count())).toList();
	}

	public static Block machine(MachineRecipeKind kind) {
		return ProcessingContent.RECIPE_MACHINES.get(kind).block();
	}

	/** Electric furnaces run the recipes of the vanilla furnace. */
	public static boolean smelts(Item item) {
		return item == ProcessingContent.ELECTRIC_FURNACE.block().asItem() || item == ProcessingContent.INDUCTION_FURNACE.block().asItem();
	}

	/** Whether a recipe viewer or the manual can show what this machine does. */
	public static boolean hasRecipes(Block machine) {
		return smelts(machine.asItem()) || Arrays.stream(MachineRecipeKind.values()).anyMatch(kind -> machine(kind) == machine)
			|| Arrays.stream(ExtraRecipeViews.Category.values()).anyMatch(category -> category.machine() == machine);
	}

	public static Component title(MachineRecipeKind kind) {
		return Component.translatable(MachineText.categoryKey(kind.id()));
	}

	/** Energy and time of one operation without upgrades. */
	public static Component energy(MachineRecipeKind kind) {
		int ticks = kind.ticks();
		return Component.translatable(MachineText.RECIPE_ENERGY, ticks * kind.euPerTick(), ticks / 20);
	}

	public static Component chance(float chance) {
		return Component.translatable(MachineText.CHANCE, Math.round(chance * 100));
	}
}

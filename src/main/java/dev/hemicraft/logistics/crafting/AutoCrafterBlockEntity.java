package dev.hemicraft.logistics.crafting;

import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import java.util.Map;
import java.util.LinkedHashMap;
import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.logistics.LogisticsContent;
import dev.hemicraft.logistics.quarry.Drill;
import dev.hemicraft.machine.MachineBlockEntity;
import dev.hemicraft.machine.MachineLayout;
import dev.hemicraft.machine.MachineMenu;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Crafts automatically from its 3×3 grid. The player lays out the recipe with real items; pipes and hoppers can only
 * top up slots that already hold the same item, and a stackable ingredient is never used up completely, so the
 * pattern stays. One craft every {@link #CRAFT_TICKS} ticks for {@link #EU_PER_TICK} EU/t; results go to the output
 * slot, which pipes can pull from. Container remainders (empty buckets) go into neighbouring inventories or fall out.
 */
public class AutoCrafterBlockEntity extends MachineBlockEntity {
	public static final int GRID = 9;
	public static final int OUTPUT = 9;
	public static final int CRAFT_TICKS = 20;
	public static final long EU_PER_TICK = 2;

	private @Nullable RecipeHolder<CraftingRecipe> lastRecipe;

	public AutoCrafterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state, 1_000, EnergyTier.LV, EnergyTier.LV.packet(), EnergyTier.ULV, 0);
	}

	@Override
	public MachineLayout layout() {
		return LogisticsContent.AUTO_CRAFTER_LAYOUT;
	}

	@Override
	protected MenuType<MachineMenu> menuType() {
		return LogisticsContent.AUTO_CRAFTER_MENU;
	}

	/** Automation only tops up the pattern: the slot must already hold the same item. */
	@Override
	public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
		if (slot >= GRID || !super.canPlaceItemThroughFace(slot, stack, side)) {
			return false;
		}
		ItemStack held = items.get(slot);
		return !held.isEmpty() && ItemStack.isSameItemSameComponents(held, stack);
	}

	@Override
	protected void tick(ServerLevel level) {
		Optional<RecipeHolder<CraftingRecipe>> recipe = findRecipe(level);
		boolean working = recipe.isPresent() && ingredientsToSpare() && energy.stored() >= upgrades().energyPerTick(EU_PER_TICK, CRAFT_TICKS);
		if (working) {
			ItemStack result = recipe.get().value().assemble(input().input());
			if (!fits(result)) {
				working = false;
			} else {
				energy.consume(upgrades().energyPerTick(EU_PER_TICK, CRAFT_TICKS));
				progress += 1000 / upgrades().time(CRAFT_TICKS);
				if (progress >= 1000) {
					progress = 0;
					craft(level, recipe.get().value(), result);
				}
			}
		}
		if (!working) {
			progress = 0;
		}
		rate = working ? (int) (upgrades().energyPerTick(EU_PER_TICK, CRAFT_TICKS) * 10) : 0;
		setActive(level, working);
	}

	/** What one craft takes and gives, for crafting on request (ADR-0069). */
	public record Pattern(ItemStack result, Map<ItemVariant, Integer> ingredients) {
	}

	/** The recipe laid out in the grid, one of each item, or null. */
	public @Nullable Pattern pattern(ServerLevel level) {
		return findRecipe(level).map(recipe -> {
			Map<ItemVariant, Integer> ingredients = new LinkedHashMap<>();
			for (int slot = 0; slot < GRID; slot++) {
				if (!items.get(slot).isEmpty()) {
					ingredients.merge(ItemVariant.of(items.get(slot)), 1, Integer::sum);
				}
			}
			return new Pattern(recipe.value().assemble(input().input()), ingredients);
		}).orElse(null);
	}

	/** EU for one craft on request. */
	public long craftCost() {
		return upgrades().energyPerTick(EU_PER_TICK, CRAFT_TICKS) * upgrades().time(CRAFT_TICKS);
	}

	/** Ticks one craft on request takes. */
	public int craftTime() {
		return upgrades().time(CRAFT_TICKS);
	}

	/**
	 * Crafts once for a terminal: takes the ingredients from {@code take}, which returns false if they are not there, and
	 * hands the result and remainders to {@code give}. The grid itself is not touched.
	 */
	public boolean craftOnRequest(ServerLevel level, java.util.function.Predicate<Map<ItemVariant, Integer>> take,
			java.util.function.Consumer<ItemStack> give) {
		Optional<RecipeHolder<CraftingRecipe>> recipe = findRecipe(level);
		Pattern pattern = pattern(level);
		if (recipe.isEmpty() || pattern == null || energy.stored() < craftCost() || !take.test(pattern.ingredients())) {
			return false;
		}
		energy.consume(craftCost());
		NonNullList<ItemStack> one = NonNullList.withSize(GRID, ItemStack.EMPTY);
		for (int slot = 0; slot < GRID; slot++) {
			one.set(slot, items.get(slot).copyWithCount(1));
		}
		CraftingInput input = CraftingInput.ofPositioned(3, 3, one).input();
		give.accept(recipe.get().value().assemble(input));
		for (ItemStack remainder : recipe.get().value().getRemainingItems(input)) {
			if (!remainder.isEmpty()) {
				give.accept(remainder.copy());
			}
		}
		return true;
	}

	private CraftingInput.Positioned input() {
		return CraftingInput.ofPositioned(3, 3, items.subList(0, GRID));
	}

	private Optional<RecipeHolder<CraftingRecipe>> findRecipe(ServerLevel level) {
		CraftingInput input = input().input();
		if (input.isEmpty()) {
			return Optional.empty();
		}
		Optional<RecipeHolder<CraftingRecipe>> recipe = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, level, lastRecipe);
		recipe.ifPresent(holder -> lastRecipe = holder);
		return recipe;
	}

	/** Every stackable ingredient must have one more than the pattern copy. */
	private boolean ingredientsToSpare() {
		for (int slot = 0; slot < GRID; slot++) {
			ItemStack stack = items.get(slot);
			if (!stack.isEmpty() && stack.isStackable() && stack.getCount() < 2) {
				return false;
			}
		}
		return true;
	}

	private boolean fits(ItemStack result) {
		ItemStack output = items.get(OUTPUT);
		return output.isEmpty() || ItemStack.isSameItemSameComponents(output, result)
			&& output.getCount() + result.getCount() <= output.getMaxStackSize();
	}

	private void craft(ServerLevel level, CraftingRecipe recipe, ItemStack result) {
		CraftingInput.Positioned positioned = input();
		CraftingInput input = positioned.input();
		NonNullList<ItemStack> remainders = recipe.getRemainingItems(input);
		List<ItemStack> leftovers = new ArrayList<>();
		for (int y = 0; y < input.height(); y++) {
			for (int x = 0; x < input.width(); x++) {
				int slot = x + positioned.left() + (y + positioned.top()) * 3;
				items.get(slot).shrink(1);
				ItemStack remainder = remainders.get(x + y * input.width());
				if (!remainder.isEmpty()) {
					leftovers.add(remainder.copy());
				}
			}
		}
		ItemStack output = items.get(OUTPUT);
		if (output.isEmpty()) {
			items.set(OUTPUT, result);
		} else {
			output.grow(result.getCount());
		}
		Drill.output(level, worldPosition, NonNullList.create(), leftovers);
		setChanged();
	}
}

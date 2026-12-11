package dev.hemicraft.client.compat.rei;

import dev.hemicraft.HeMiCraft;
import dev.hemicraft.client.compat.ExtraRecipeViews;
import dev.hemicraft.client.compat.ExtraRecipeViews.Slot;
import dev.hemicraft.client.compat.ExtraRecipeViews.View;
import java.util.List;
import java.util.Optional;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.Display;
import me.shedaniel.rei.api.common.display.DisplaySerializer;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.util.EntryIngredients;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;

/** A process that is not a data recipe. The client builds these itself, so they are never sent. */
record ExtraDisplay(View view) implements Display {
	static CategoryIdentifier<ExtraDisplay> category(ExtraRecipeViews.Category category) {
		return CategoryIdentifier.of(HeMiCraft.id(category.id()));
	}

	/** Fluids appear as their buckets; REI draws our own fluids as empty slots. */
	private static EntryIngredient entries(Slot slot) {
		EntryIngredient entries = slot.fluid() != null ? EntryIngredients.of(BuiltInRegistries.ITEM.getValueOrThrow(slot.fluid().getBucket()))
			: EntryIngredients.ofItemStacks(slot.items());
		return slot.tooltip() == null ? entries : entries.map(stack -> stack.copy().tooltip(slot.tooltip()));
	}

	@Override
	public List<EntryIngredient> getInputEntries() {
		return view.inputs().stream().map(ExtraDisplay::entries).toList();
	}

	@Override
	public List<EntryIngredient> getOutputEntries() {
		return view.outputs().stream().map(ExtraDisplay::entries).toList();
	}

	@Override
	public CategoryIdentifier<?> getCategoryIdentifier() {
		return category(view.category());
	}

	@Override
	public Optional<Identifier> getDisplayLocation() {
		return Optional.empty();
	}

	@Override
	public @Nullable DisplaySerializer<? extends Display> getSerializer() {
		return null;
	}
}

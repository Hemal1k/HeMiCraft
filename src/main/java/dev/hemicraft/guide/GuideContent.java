package dev.hemicraft.guide;

import dev.hemicraft.core.registry.Reg;
import dev.hemicraft.core.registry.Tab;
import java.util.List;
import net.fabricmc.fabric.api.recipe.v1.sync.RecipeSynchronization;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;

/** The Engineer's Manual, the in-game guidebook (ADR-0029). */
public final class GuideContent {
	/** Chapter order; names are {@code guide.hemicraft.category.<id>}. */
	public static final List<String> CATEGORIES = List.of("basics", "energy", "machines", "logistics", "redstone", "tools",
		"advanced");
	public static final String TITLE = "guide.hemicraft.title";
	public static final String CATEGORY_PREFIX = "guide.hemicraft.category.";

	public static final GuideItem MANUAL = Reg.item("engineers_manual", GuideItem::new, new Item.Properties().stacksTo(1),
		"Engineer's Manual", Reg.ItemModel.FLAT, Tab.TOOLS);

	private GuideContent() {
	}

	public static void init() {
		FirstManual.init();
		// the recipe pages of the manual work without a recipe viewer, so the client needs the vanilla recipe types too
		for (String type : List.of("crafting_shaped", "crafting_shapeless", "crafting_transmute", "smelting", "blasting", "stonecutting",
				"smithing_transform")) {
			BuiltInRegistries.RECIPE_SERIALIZER.getOptional(Identifier.withDefaultNamespace(type))
				.ifPresent(RecipeSynchronization::synchronizeRecipeSerializer);
		}
	}
}

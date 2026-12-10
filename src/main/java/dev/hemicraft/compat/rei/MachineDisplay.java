package dev.hemicraft.compat.rei;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.hemicraft.HeMiCraft;
import dev.hemicraft.machine.recipe.MachineRecipe;
import dev.hemicraft.machine.recipe.MachineRecipeKind;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.DisplaySerializer;
import me.shedaniel.rei.api.common.display.basic.BasicDisplay;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.util.EntryIngredients;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * REI display of one {@link MachineRecipe}: input stacks, then the result and the optional secondary output. Displays are
 * built from the server's recipes and synchronised by REI, so this class only uses REI's common API.
 */
public final class MachineDisplay extends BasicDisplay {
	public static final Map<MachineRecipeKind, CategoryIdentifier<MachineDisplay>> CATEGORIES = new EnumMap<>(MachineRecipeKind.class);

	static {
		for (MachineRecipeKind kind : MachineRecipeKind.values()) {
			CATEGORIES.put(kind, CategoryIdentifier.of(HeMiCraft.id(kind.id())));
		}
	}

	private static final Codec<MachineRecipeKind> KIND_CODEC = StringRepresentable.fromValues(MachineRecipeKind::values);

	public static final DisplaySerializer<MachineDisplay> SERIALIZER = DisplaySerializer.of(
		RecordCodecBuilder.<MachineDisplay>mapCodec(i -> i.group(
			KIND_CODEC.fieldOf("kind").forGetter(MachineDisplay::kind),
			EntryIngredient.codec().listOf().fieldOf("inputs").forGetter(MachineDisplay::getInputEntries),
			EntryIngredient.codec().listOf().fieldOf("outputs").forGetter(MachineDisplay::getOutputEntries),
			Identifier.CODEC.optionalFieldOf("location").forGetter(MachineDisplay::getDisplayLocation),
			Codec.FLOAT.optionalFieldOf("chance", 0.0F).forGetter(MachineDisplay::chance)
		).apply(i, MachineDisplay::new)),
		StreamCodec.composite(
			ByteBufCodecs.idMapper(id -> MachineRecipeKind.values()[id], MachineRecipeKind::ordinal), MachineDisplay::kind,
			EntryIngredient.streamCodec().apply(ByteBufCodecs.list()), MachineDisplay::getInputEntries,
			EntryIngredient.streamCodec().apply(ByteBufCodecs.list()), MachineDisplay::getOutputEntries,
			ByteBufCodecs.optional(Identifier.STREAM_CODEC), MachineDisplay::getDisplayLocation,
			ByteBufCodecs.FLOAT, MachineDisplay::chance,
			MachineDisplay::new));

	private final MachineRecipeKind kind;
	private final float chance;

	public MachineDisplay(MachineRecipeKind kind, List<EntryIngredient> inputs, List<EntryIngredient> outputs, Optional<Identifier> location,
			float chance) {
		super(inputs, outputs, location);
		this.kind = kind;
		this.chance = chance;
	}

	@SuppressWarnings("deprecation") // Ingredient.items() is the only way to list the accepted items
	public static MachineDisplay of(RecipeHolder<MachineRecipe> holder) {
		MachineRecipe recipe = holder.value();
		List<ItemStack> inputs = recipe.ingredient().items().map(item -> new ItemStack(item, recipe.count())).toList();
		List<EntryIngredient> outputs = new ArrayList<>();
		outputs.add(EntryIngredients.of(recipe.result()));
		recipe.secondary().ifPresent(secondary -> outputs.add(EntryIngredients.of(secondary.item())));
		return new MachineDisplay(recipe.kind(), List.of(EntryIngredients.ofItemStacks(inputs)), outputs,
			Optional.of(holder.id().identifier()), recipe.secondary().map(MachineRecipe.Secondary::chance).orElse(0.0F));
	}

	public MachineRecipeKind kind() {
		return kind;
	}

	/** Chance of the secondary output (second output entry), 0 when there is none. */
	public float chance() {
		return chance;
	}

	@Override
	public CategoryIdentifier<?> getCategoryIdentifier() {
		return CATEGORIES.get(kind);
	}

	@Override
	public DisplaySerializer<? extends MachineDisplay> getSerializer() {
		return SERIALIZER;
	}
}

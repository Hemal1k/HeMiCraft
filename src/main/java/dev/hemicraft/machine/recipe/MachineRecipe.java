package dev.hemicraft.machine.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Single-input processing recipe shared by the macerator, extractor and compressor: {@code count} items matching
 * {@code ingredient} become {@code result}, plus an optional {@code secondary} output with a chance. Processing time
 * and energy are properties of the machine, as in IC2.
 */
public final class MachineRecipe implements Recipe<SingleRecipeInput> {
	private final MachineRecipeKind kind;
	private final Recipe.CommonInfo commonInfo;
	private final Ingredient ingredient;
	private final int count;
	private final ItemStackTemplate result;
	private final Optional<Secondary> secondary;
	private @Nullable PlacementInfo placementInfo;

	/** Extra output produced with probability {@code chance} (0–1). */
	public record Secondary(ItemStackTemplate item, float chance) {
		public static final Codec<Secondary> CODEC = RecordCodecBuilder.create(i -> i.group(
			ItemStackTemplate.CODEC.fieldOf("item").forGetter(Secondary::item),
			Codec.floatRange(0.0F, 1.0F).optionalFieldOf("chance", 1.0F).forGetter(Secondary::chance)
		).apply(i, Secondary::new));
		public static final StreamCodec<RegistryFriendlyByteBuf, Secondary> STREAM_CODEC = StreamCodec.composite(
			ItemStackTemplate.STREAM_CODEC, Secondary::item, ByteBufCodecs.FLOAT, Secondary::chance, Secondary::new);
	}

	public MachineRecipe(MachineRecipeKind kind, Recipe.CommonInfo commonInfo, Ingredient ingredient, int count, ItemStackTemplate result,
			Optional<Secondary> secondary) {
		this.kind = kind;
		this.commonInfo = commonInfo;
		this.ingredient = ingredient;
		this.count = count;
		this.result = result;
		this.secondary = secondary;
	}

	static MapCodec<MachineRecipe> codec(MachineRecipeKind kind) {
		return RecordCodecBuilder.mapCodec(i -> i.group(
			Recipe.CommonInfo.MAP_CODEC.forGetter(r -> r.commonInfo),
			Ingredient.CODEC.fieldOf("ingredient").forGetter(MachineRecipe::ingredient),
			ExtraCodecs.intRange(1, 64).optionalFieldOf("count", 1).forGetter(MachineRecipe::count),
			ItemStackTemplate.CODEC.fieldOf("result").forGetter(MachineRecipe::result),
			Secondary.CODEC.optionalFieldOf("secondary").forGetter(MachineRecipe::secondary)
		).apply(i, (info, ingredient, count, result, secondary) -> new MachineRecipe(kind, info, ingredient, count, result, secondary)));
	}

	static StreamCodec<RegistryFriendlyByteBuf, MachineRecipe> streamCodec(MachineRecipeKind kind) {
		return StreamCodec.composite(
			Recipe.CommonInfo.STREAM_CODEC, r -> r.commonInfo,
			Ingredient.CONTENTS_STREAM_CODEC, MachineRecipe::ingredient,
			ByteBufCodecs.VAR_INT, MachineRecipe::count,
			ItemStackTemplate.STREAM_CODEC, MachineRecipe::result,
			ByteBufCodecs.optional(Secondary.STREAM_CODEC), MachineRecipe::secondary,
			(info, ingredient, count, result, secondary) -> new MachineRecipe(kind, info, ingredient, count, result, secondary));
	}

	public MachineRecipeKind kind() {
		return kind;
	}

	public Ingredient ingredient() {
		return ingredient;
	}

	public int count() {
		return count;
	}

	public ItemStackTemplate result() {
		return result;
	}

	public Optional<Secondary> secondary() {
		return secondary;
	}

	@Override
	public boolean matches(SingleRecipeInput input, Level level) {
		return ingredient.test(input.item()) && input.item().getCount() >= count;
	}

	@Override
	public ItemStack assemble(SingleRecipeInput input) {
		return result.create();
	}

	@Override
	public boolean showNotification() {
		return commonInfo.showNotification();
	}

	@Override
	public String group() {
		return "";
	}

	@Override
	public RecipeSerializer<MachineRecipe> getSerializer() {
		return kind.serializer();
	}

	@Override
	public RecipeType<MachineRecipe> getType() {
		return kind.type();
	}

	@Override
	public PlacementInfo placementInfo() {
		if (placementInfo == null) {
			placementInfo = PlacementInfo.create(ingredient);
		}
		return placementInfo;
	}

	@Override
	public RecipeBookCategory recipeBookCategory() {
		return MachineRecipeKind.BOOK_CATEGORY;
	}
}

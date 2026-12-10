package dev.hemicraft.machine.recipe;

import dev.hemicraft.HeMiCraft;
import net.fabricmc.fabric.api.recipe.v1.sync.RecipeSynchronization;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;

/** The machine recipe types that share {@link MachineRecipe}; each has its own type and serializer id. */
public enum MachineRecipeKind implements StringRepresentable {
	MACERATING("macerating", 300, 2),
	EXTRACTING("extracting", 300, 2),
	COMPRESSING("compressing", 300, 2),
	/** Ore washing plant (ADR-0069): crushed ore and water become purified ore and tiny dust. */
	ORE_WASHING("ore_washing", 400, 4),
	/** Thermal centrifuge (ADR-0069): crushed or purified ore becomes dust and a tiny pile of the metal found with it. */
	THERMAL_CENTRIFUGING("thermal_centrifuging", 500, 48);

	/** Machine recipes never appear in the vanilla recipe book; the category only satisfies the interface. */
	static final RecipeBookCategory BOOK_CATEGORY = Registry.register(BuiltInRegistries.RECIPE_BOOK_CATEGORY,
		HeMiCraft.id("machine"), new RecipeBookCategory());

	private final String id;
	private final int ticks;
	private final long euPerTick;
	private final RecipeType<MachineRecipe> type;
	private final RecipeSerializer<MachineRecipe> serializer;

	MachineRecipeKind(String id, int ticks, long euPerTick) {
		this.id = id;
		this.ticks = ticks;
		this.euPerTick = euPerTick;
		String name = id;
		this.type = Registry.register(BuiltInRegistries.RECIPE_TYPE, HeMiCraft.id(id), new RecipeType<MachineRecipe>() {
			@Override
			public String toString() {
				return name;
			}
		});
		this.serializer = Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, HeMiCraft.id(id),
			new RecipeSerializer<>(MachineRecipe.codec(this), MachineRecipe.streamCodec(this)));
		// Since 1.21.2 the server keeps recipes to itself; recipe viewers on the client need these.
		RecipeSynchronization.synchronizeRecipeSerializer(serializer);
	}

	/** Ticks of one operation without upgrades. */
	public int ticks() {
		return ticks;
	}

	/** EU/t without upgrades. */
	public long euPerTick() {
		return euPerTick;
	}

	public String id() {
		return id;
	}

	@Override
	public String getSerializedName() {
		return id;
	}

	public RecipeType<MachineRecipe> type() {
		return type;
	}

	public RecipeSerializer<MachineRecipe> serializer() {
		return serializer;
	}

	/** Forces registration during mod init. */
	public static void init() {
	}
}

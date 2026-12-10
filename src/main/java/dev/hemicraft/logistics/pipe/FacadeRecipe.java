package dev.hemicraft.logistics.pipe;

import com.mojang.serialization.MapCodec;
import dev.hemicraft.logistics.LogisticsContent;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.jspecify.annotations.Nullable;

/** One facade-capable block and one cobblestone transport pipe, anywhere in the grid, make six facades of that block. */
public class FacadeRecipe extends CustomRecipe {
	public static final MapCodec<FacadeRecipe> MAP_CODEC = MapCodec.unit(FacadeRecipe::new);
	public static final StreamCodec<RegistryFriendlyByteBuf, FacadeRecipe> STREAM_CODEC = StreamCodec.unit(new FacadeRecipe());
	public static final RecipeSerializer<FacadeRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

	@Override
	public boolean matches(CraftingInput input, Level level) {
		return block(input) != null;
	}

	@Override
	public ItemStack assemble(CraftingInput input) {
		Block block = block(input);
		return block == null ? ItemStack.EMPTY : FacadeItem.of(block, FacadeItem.PER_CRAFT);
	}

	/** The block to copy if the grid holds exactly that block and one cobblestone pipe. */
	private static @Nullable Block block(CraftingInput input) {
		Block block = null;
		boolean pipe = false;
		for (int i = 0; i < input.size(); i++) {
			ItemStack stack = input.getItem(i);
			if (stack.isEmpty()) {
				continue;
			}
			if (stack.is(LogisticsContent.ITEM_PIPES.get(PipeType.COBBLESTONE).asItem()) && !pipe) {
				pipe = true;
			} else if (block == null && stack.getItem() instanceof BlockItem item && FacadeItem.valid(item.getBlock())) {
				block = item.getBlock();
			} else {
				return null;
			}
		}
		return pipe ? block : null;
	}

	@Override
	public RecipeSerializer<FacadeRecipe> getSerializer() {
		return SERIALIZER;
	}
}

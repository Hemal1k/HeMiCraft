package dev.hemicraft.logistics.pipe;

import dev.hemicraft.core.item.CreativeStacks;
import dev.hemicraft.logistics.LogisticsContent;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * A pipe facade (ADR-0034): a plate covering one side of a pipe that looks like the block it was made from. Right-click
 * a pipe side to fit it; sneak-right-click the facade with an empty hand to take it off. Made from any full, plain
 * block (no block entity) and a cobblestone transport pipe.
 */
public class FacadeItem extends Item implements CreativeStacks {
	/** Facades made per craft. */
	public static final int PER_CRAFT = 6;
	private static final List<Block> SHOWCASE = List.of(Blocks.STONE, Blocks.COBBLESTONE, Blocks.STONE_BRICKS, Blocks.SMOOTH_STONE,
		Blocks.BRICKS, Blocks.OAK_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.GLASS, Blocks.IRON_BLOCK, Blocks.QUARTZ_BLOCK,
		Blocks.TERRACOTTA, Blocks.DEEPSLATE_TILES);

	public FacadeItem(Properties properties) {
		super(properties);
	}

	/** Whether {@code block} can be made into a facade: a full cube drawn from its model, without a block entity. */
	public static boolean valid(Block block) {
		if (block instanceof EntityBlock || block instanceof AbstractPipeBlock || block.asItem() == Items.AIR) {
			return false;
		}
		BlockState state = block.defaultBlockState();
		return state.getRenderShape() == RenderShape.MODEL && Block.isShapeFullBlock(state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO));
	}

	public static ItemStack of(Block block, int count) {
		ItemStack stack = new ItemStack(LogisticsContent.FACADE, count);
		stack.set(LogisticsContent.FACADE_BLOCK, block);
		return stack;
	}

	public static @Nullable Block block(ItemStack stack) {
		Block block = stack.get(LogisticsContent.FACADE_BLOCK);
		return block != null && valid(block) ? block : null;
	}

	@Override
	public Component getName(ItemStack stack) {
		Block block = block(stack);
		return block == null ? super.getName(stack) : Component.translatable(getDescriptionId() + ".of", block.getName());
	}

	@Override
	public List<ItemStack> creativeStacks() {
		return SHOWCASE.stream().map(block -> of(block, 1)).toList();
	}
}

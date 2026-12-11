package dev.hemicraft.materials;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import dev.hemicraft.core.BlockSounds;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.world.level.block.sounds.BlockSoundSets;

/** Treetap: extracts 1–3 sticky resin from a wet resin spot on a rubber log (IC2 numbers). */
public class TreetapItem extends Item {
	public TreetapItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		BlockState state = level.getBlockState(pos);
		Direction face = context.getClickedFace();
		if (!(state.getBlock() instanceof RubberLogBlock) || state.getValue(RubberLogBlock.RESIN) != Resin.WET
				|| state.getValue(RubberLogBlock.FACING) != face || state.getValue(RubberLogBlock.AXIS) != Direction.Axis.Y) {
			return InteractionResult.PASS;
		}
		if (!level.isClientSide()) {
			int amount = 1 + level.getRandom().nextInt(3);
			Block.popResourceFromFace(level, pos, face, new ItemStack(Materials.RESIN, amount));
			level.setBlock(pos, state.setValue(RubberLogBlock.RESIN, Resin.DRY), Block.UPDATE_ALL);
			level.gameEvent(context.getPlayer(), GameEvent.BLOCK_CHANGE, pos);
			if (context.getPlayer() != null) {
				context.getItemInHand().hurtAndBreak(1, context.getPlayer(), context.getHand());
			}
		}
		BlockSounds.play(level, context.getPlayer(), pos, BlockSoundSets.SLIME_BLOCK, BlockSoundSet::breakSound, 0.8F, 1.2F);
		return InteractionResult.SUCCESS;
	}
}

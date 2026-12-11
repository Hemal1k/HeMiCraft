package dev.hemicraft.core.item;

import dev.hemicraft.energy.cable.CableBlock;
import net.minecraft.world.item.ItemStack;
import dev.hemicraft.redstone.RedstoneContent;
import dev.hemicraft.machine.MachineBlock;
import dev.hemicraft.HeMiCraft;
import dev.hemicraft.materials.Resin;
import dev.hemicraft.materials.RubberLogBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.FrontAndTop;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import dev.hemicraft.core.BlockSounds;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.world.level.block.sounds.BlockSoundSets;

/**
 * Universal wrench (one tool for all three source mods). Right click rotates a block: blocks with a full facing
 * turn towards the clicked face (or away if they already face it), pillars cycle their axis (checked before horizontal
 * facing), horizontal blocks turn clockwise. Works on HeMiCraft blocks and on vanilla blocks in {@link #ROTATABLE}.
 * Sneak + right click takes a machine off.
 */
public class WrenchItem extends Item {
	/** Extra (non HeMiCraft) blocks the wrench may rotate. */
	public static final TagKey<Block> ROTATABLE = TagKey.create(Registries.BLOCK, HeMiCraft.id("wrench_rotatable"));

	/** Wrenches, and the screwdriver of old worlds: they turn and set up gates and pipe gates too. */
	public static boolean isWrench(ItemStack stack) {
		return stack.getItem() instanceof WrenchItem || stack.is(RedstoneContent.SCREWDRIVER);
	}

	public WrenchItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		BlockState state = level.getBlockState(pos);
		if (state.getBlock() instanceof MachineBlock && context.getPlayer() != null && context.getPlayer().isSecondaryUseActive()) {
			if (!level.isClientSide()) {
				level.destroyBlock(pos, true, context.getPlayer());
			}
			return InteractionResult.SUCCESS;
		}
		if (context.getPlayer() != null && context.getPlayer().isSecondaryUseActive() && CableBlock.removeCore(level, pos)) {
			BlockSounds.play(level, context.getPlayer(), pos, BlockSoundSets.COPPER, BlockSoundSet::breakSound, 1.0F, 1.2F);
			return InteractionResult.SUCCESS;
		}
		if (!canRotate(state)) {
			return InteractionResult.PASS;
		}
		BlockState rotated = rotate(state, context.getClickedFace());
		if (rotated == state || !rotated.canSurvive(level, pos)) {
			return InteractionResult.PASS;
		}
		if (!level.isClientSide()) {
			level.setBlock(pos, rotated, Block.UPDATE_ALL);
		}
		level.playSound(context.getPlayer(), pos, SoundEvents.ITEM_FRAME_ROTATE_ITEM, SoundSource.BLOCKS, 0.8F, 1.0F);
		return InteractionResult.SUCCESS;
	}

	static boolean canRotate(BlockState state) {
		if (state.getBlock() instanceof RubberLogBlock && state.getValue(RubberLogBlock.RESIN) != Resin.NONE) {
			return false; // natural logs with a resin spot stay as generated
		}
		return state.is(ROTATABLE) || HeMiCraft.MOD_ID.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace());
	}

	/** Pure rotation rule, also used by GameTests. */
	public static BlockState rotate(BlockState state, Direction clickedFace) {
		if (state.hasProperty(BlockStateProperties.FACING)) {
			Direction current = state.getValue(BlockStateProperties.FACING);
			Direction target = current == clickedFace ? clickedFace.getOpposite() : clickedFace;
			return state.setValue(BlockStateProperties.FACING, target);
		}
		if (state.hasProperty(BlockStateProperties.FACING_HOPPER)) {
			return clickedFace == Direction.UP ? state : state.setValue(BlockStateProperties.FACING_HOPPER, clickedFace);
		}
		if (state.hasProperty(BlockStateProperties.ORIENTATION)) {
			FrontAndTop current = state.getValue(BlockStateProperties.ORIENTATION);
			Direction front = current.front() == clickedFace ? clickedFace.getOpposite() : clickedFace;
			Direction top = front.getAxis().isHorizontal() ? Direction.UP : current.top().getAxis().isHorizontal() ? current.top() : current.front();
			return state.setValue(BlockStateProperties.ORIENTATION, FrontAndTop.fromFrontAndTop(front, top));
		}
		if (state.hasProperty(BlockStateProperties.AXIS)) {
			Direction.Axis axis = state.getValue(BlockStateProperties.AXIS);
			Direction.Axis next = Direction.Axis.values()[(axis.ordinal() + 1) % Direction.Axis.values().length];
			return state.setValue(BlockStateProperties.AXIS, next);
		}
		if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
			return state.setValue(BlockStateProperties.HORIZONTAL_FACING, state.getValue(BlockStateProperties.HORIZONTAL_FACING).getClockWise());
		}
		return state;
	}
}

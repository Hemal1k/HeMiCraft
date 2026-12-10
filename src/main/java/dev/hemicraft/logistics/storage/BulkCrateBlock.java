package dev.hemicraft.logistics.storage;

import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.item.PlayerInventoryStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Crate for a lot of one item (ADR-0039). Use it with an item to put that in, with an empty hand to take a stack out, and with an
 * empty hand while sneaking to put in everything that matches.
 */
public final class BulkCrateBlock extends Block implements EntityBlock {
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;

	public BulkCrateBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new BulkCrateBlockEntity(pos, state);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
			BlockHitResult hit) {
		if (stack.isEmpty() || !(level.getBlockEntity(pos) instanceof BulkCrateBlockEntity crate)) {
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}
		if (!crate.storage.variant.isBlank() && !crate.storage.variant.matches(stack)) {
			return InteractionResult.PASS; // blocks and tools in the hand work as usual
		}
		if (!level.isClientSide()) {
			try (Transaction transaction = Transaction.openOuter()) {
				int moved = (int) crate.storage.insert(ItemVariant.of(stack), stack.getCount(), transaction);
				transaction.commit();
				stack.shrink(moved);
				sound(level, pos, moved > 0);
			}
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level.getBlockEntity(pos) instanceof BulkCrateBlockEntity crate && !level.isClientSide() && !crate.storage.variant.isBlank()) {
			PlayerInventoryStorage inventory = PlayerInventoryStorage.of(player);
			ItemVariant variant = crate.storage.variant;
			long moved = player.isSecondaryUseActive()
				? StorageUtil.move(inventory, crate.storage, variant::equals, Long.MAX_VALUE, null)
				: StorageUtil.move(crate.storage, inventory, v -> true, variant.toStack().getMaxStackSize(), null);
			sound(level, pos, moved > 0);
		}
		return InteractionResult.SUCCESS;
	}

	private static void sound(Level level, BlockPos pos, boolean moved) {
		if (moved) {
			level.playSound(null, pos, SoundEvents.BARREL_OPEN, SoundSource.BLOCKS, 0.4F, 1.3F);
		}
	}

	@Override
	protected boolean hasAnalogOutputSignal(BlockState state) {
		return true;
	}

	@Override
	protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
		return level.getBlockEntity(pos) instanceof BulkCrateBlockEntity crate ? crate.comparatorLevel() : 0;
	}
}

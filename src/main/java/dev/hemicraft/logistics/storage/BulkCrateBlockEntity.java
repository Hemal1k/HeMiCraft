package dev.hemicraft.logistics.storage;

import dev.hemicraft.logistics.LogisticsContent;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.item.base.SingleItemStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.core.HolderGetter;

/** Sixty-four stacks of one kind of item (ADR-0039). The kind stays chosen for as long as anything is inside. */
public final class BulkCrateBlockEntity extends BlockEntity {
	public static final int STACKS = 64;

	public final SingleItemStorage storage = new SingleItemStorage() {
		@Override
		protected long getCapacity(ItemVariant variant) {
			return (long) STACKS * (variant.isBlank() ? 64 : variant.toStack().getMaxStackSize());
		}

		@Override
		protected boolean canInsert(ItemVariant variant) {
			return variant.getItem().canFitInsideContainerItems();
		}

		@Override
		protected void onFinalCommit() {
			changed();
		}
	};

	public BulkCrateBlockEntity(BlockPos pos, BlockState state) {
		super(LogisticsContent.BULK_CRATE_ENTITY, pos, state);
	}

	private void changed() {
		setChanged();
		if (level != null && !level.isClientSide()) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	public int comparatorLevel() {
		return storage.amount == 0 ? 0 : 1 + (int) (14 * storage.amount / storage.getCapacity());
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);
		while (level != null && storage.amount > 0) {
			ItemStack stack = storage.variant.toStack();
			stack.setCount((int) Math.min(storage.amount, stack.getMaxStackSize()));
			storage.amount -= stack.getCount();
			Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		storage.readValue(input);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		storage.writeValue(output);
	}

	@Override
	public ClientboundBlockEntityDataPacket getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
		return saveCustomOnly(registries);
	}
}

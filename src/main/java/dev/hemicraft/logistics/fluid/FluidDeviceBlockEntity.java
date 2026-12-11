package dev.hemicraft.logistics.fluid;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.base.SingleFluidStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;
import net.minecraft.core.HolderGetter;

/** A block entity built around one fluid tank: tank, pump and flood gate. Syncs the tank to clients a few times a second. */
public abstract class FluidDeviceBlockEntity extends BlockEntity {
	private static final int SYNC_INTERVAL = 5;

	public final SingleFluidStorage tank;
	private long syncedAmount = -1;
	private FluidVariant syncedVariant = FluidVariant.blank();

	protected FluidDeviceBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, long buckets) {
		super(type, pos, state);
		long capacity = buckets * FluidConstants.BUCKET;
		this.tank = new SingleFluidStorage() {
			@Override
			protected long getCapacity(FluidVariant variant) {
				return capacity;
			}

			@Override
			protected boolean canInsert(FluidVariant variant) {
				return acceptsFluid(variant);
			}

			@Override
			protected void onFinalCommit() {
				setChanged();
			}
		};
	}

	/** Which fluids the tank takes at all. */
	protected boolean acceptsFluid(FluidVariant variant) {
		return true;
	}

	/** What pipes and other mods see on {@code side}. */
	public abstract Storage<FluidVariant> storage(@Nullable Direction side);

	/** What a player's bucket talks to; null = buckets do nothing. */
	public @Nullable Storage<FluidVariant> bucketStorage() {
		return storage(null);
	}

	public void serverTick(ServerLevel level) {
		tick(level);
		if (level.getGameTime() % SYNC_INTERVAL == 0 && (tank.amount != syncedAmount || !tank.variant.equals(syncedVariant))) {
			syncedAmount = tank.amount;
			syncedVariant = tank.variant;
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	protected abstract void tick(ServerLevel level);

	public float fill() {
		return tank.getCapacity() == 0 ? 0 : (float) tank.amount / tank.getCapacity();
	}

	public int comparatorLevel() {
		return tank.amount == 0 ? 0 : 1 + (int) (14 * tank.amount / tank.getCapacity());
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		input.child("tank").ifPresent(tank::readValue);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		tank.writeValue(output.child("tank"));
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

package dev.hemicraft.processing;

import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.machine.recipe.MachineRecipeKind;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.base.SingleFluidStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Washes crushed ore (ADR-0069): a bucket of water per operation, piped into its 8-bucket tank or drawn from a water source
 * block next to it. Not a core for an industrial plant, which has no water.
 */
public class OreWashingPlantBlockEntity extends RecipeMachineBlockEntity {
	public static final long WATER_PER_OPERATION = FluidConstants.BUCKET;
	/** Drawn from each touching water source per tick. */
	public static final long WATER_PER_TICK = FluidConstants.BUCKET / 20;

	public final SingleFluidStorage tank = new SingleFluidStorage() {
		@Override
		protected long getCapacity(FluidVariant variant) {
			return 8 * FluidConstants.BUCKET;
		}

		@Override
		protected boolean canInsert(FluidVariant variant) {
			return variant.isOf(Fluids.WATER);
		}

		@Override
		protected boolean canExtract(FluidVariant variant) {
			return false;
		}

		@Override
		protected void onFinalCommit() {
			setChanged();
		}
	};

	public OreWashingPlantBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, MachineRecipeKind.ORE_WASHING, pos, state, CAPACITY, EnergyTier.LV);
	}

	@Override
	public boolean oneInput() {
		return false;
	}

	@Override
	protected boolean canWork(ServerLevel level) {
		return tank.amount >= WATER_PER_OPERATION;
	}

	@Override
	protected void onOperationDone(ServerLevel level, Operation operation) {
		tank.amount -= WATER_PER_OPERATION;
		if (tank.amount <= 0) {
			tank.amount = 0;
			tank.variant = FluidVariant.blank();
		}
		setChanged();
	}

	@Override
	protected void afterTick(ServerLevel level, boolean worked) {
		long room = tank.getCapacity() - tank.amount;
		if (room <= 0) {
			return;
		}
		long drawn = 0;
		for (Direction side : Direction.values()) {
			if (level.getFluidState(worldPosition.relative(side)).isSourceOfType(Fluids.WATER)) {
				drawn += WATER_PER_TICK;
			}
		}
		if (drawn > 0) {
			tank.variant = FluidVariant.of(Fluids.WATER);
			tank.amount += Math.min(room, drawn);
			setChanged();
		}
	}

	/** Water in the tank, in thousandths of the tank. */
	public int water() {
		return (int) (1000 * tank.amount / tank.getCapacity());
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
}

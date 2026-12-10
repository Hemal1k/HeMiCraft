package dev.hemicraft.processing;

import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.machine.recipe.MachineRecipeKind;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Spins crushed and purified ore apart (ADR-0069); a medium voltage machine, 48 EU/t. */
public class ThermalCentrifugeBlockEntity extends RecipeMachineBlockEntity {
	public ThermalCentrifugeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, MachineRecipeKind.THERMAL_CENTRIFUGING, pos, state, 24_000, EnergyTier.MV);
	}
}

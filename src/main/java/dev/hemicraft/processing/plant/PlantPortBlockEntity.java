package dev.hemicraft.processing.plant;

import net.fabricmc.fabric.api.lookup.v1.block.BlockApiLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Passes energy and items on to its plant, which makes itself known again every second. */
public final class PlantPortBlockEntity extends BlockEntity {
	@Nullable BlockPos plant;

	public PlantPortBlockEntity(BlockPos pos, BlockState state) {
		super(PlantContent.PORT_ENTITY, pos, state);
	}

	@Nullable PlantBlockEntity plant() {
		return plant != null && level != null && level.isLoaded(plant) && level.getBlockEntity(plant) instanceof PlantBlockEntity found && found.complete()
			&& found.middle().distManhattan(worldPosition) == 1 ? found : null;
	}

	<A> @Nullable A forward(BlockApiLookup<A, Direction> lookup, @Nullable Direction side) {
		PlantBlockEntity found = plant();
		return found == null || side != null && found.middle().equals(worldPosition.relative(side)) ? null : lookup.find(level, found.getBlockPos(), side);
	}
}

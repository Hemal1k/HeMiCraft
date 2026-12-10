package dev.hemicraft.nuclear;

import team.reborn.energy.api.EnergyStorage;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.server.level.ServerLevel;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.lookup.v1.block.BlockApiLookup;
import dev.hemicraft.energy.net.EnergyNets;
import dev.hemicraft.api.energy.EnergyApi;
import dev.hemicraft.api.energy.EnergyPort;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/** Placed against a nuclear reactor, adds one column of slots; using it opens the reactor (ADR-0023). */
public class ReactorChamberBlock extends Block implements EnergyPort {
	public ReactorChamberBlock(Properties properties) {
		super(properties);
	}

	/** The reactor this chamber touches, if any. */
	public static @Nullable ReactorBlockEntity reactor(BlockGetter level, BlockPos pos) {
		for (Direction direction : Direction.values()) {
			if (level.getBlockEntity(pos.relative(direction)) instanceof ReactorBlockEntity reactor) {
				return reactor;
			}
		}
		return null;
	}

	/**
	 * A chamber passes on the reactor's energy, items and redstone, because a full set of six covers every face of the
	 * reactor (ADR-0036).
	 */
	static void register(ReactorChamberBlock chamber) {
		EnergyApi.SOURCE.registerForBlocks((level, pos, state, be, side) -> forward(EnergyApi.SOURCE, level, pos, side), chamber);
		EnergyStorage.SIDED.registerForBlocks((level, pos, state, be, side) -> forward(EnergyStorage.SIDED, level, pos, side), chamber);
		ItemStorage.SIDED.registerForBlocks((level, pos, state, be, side) -> forward(ItemStorage.SIDED, level, pos, side), chamber);
	}

	private static <A> @Nullable A forward(BlockApiLookup<A, Direction> lookup, Level level, BlockPos pos, @Nullable Direction side) {
		ReactorBlockEntity reactor = reactor(level, pos);
		if (reactor == null || side != null && reactor.getBlockPos().equals(pos.relative(side))) {
			return null;
		}
		return lookup.find(level, reactor.getBlockPos(), side);
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		EnergyNets.markDirty(level);
	}

	@Override
	protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
		EnergyNets.markDirty(level);
	}

	/** Cables and pipes at the chamber connect as soon as the reactor is there. */
	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation,
			boolean movedByPiston) {
		if (block == NuclearContent.NUCLEAR_REACTOR.block()) {
			state.updateNeighbourShapes(level, pos, Block.UPDATE_CLIENTS);
		}
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		ReactorBlockEntity reactor = reactor(level, pos);
		if (reactor == null) {
			return InteractionResult.PASS;
		}
		if (!level.isClientSide()) {
			player.openMenu(reactor);
		}
		return InteractionResult.SUCCESS;
	}
}

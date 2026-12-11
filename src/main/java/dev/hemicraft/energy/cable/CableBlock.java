package dev.hemicraft.energy.cable;

import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import dev.hemicraft.redstone.RedstoneContent;
import dev.hemicraft.api.energy.EnergyPort;
import dev.hemicraft.HeMiCraft;
import dev.hemicraft.api.energy.EnergyApi;
import dev.hemicraft.api.energy.EnergyConductor;
import dev.hemicraft.energy.net.EnergyNets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathComputationType;
import team.reborn.energy.api.EnergyStorage;
import dev.hemicraft.core.BlockSounds;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

/**
 * EU cable. No block entity: the energy net reads the cable graph from the world (energy.md §4). The six
 * connection properties are only visual. The net itself asks the energy lookups directly.
 */
public class CableBlock extends PipeBlock implements EnergyConductor, SimpleWaterloggedBlock {
	public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
	/** A red alloy control core with 16 channels runs beside the conductor (ADR-0066). */
	public static final BooleanProperty CORE = BooleanProperty.create("core");
	private final CableType type;

	public CableBlock(CableType type, Properties properties) {
		super(type.thickness(), properties);
		this.type = type;
		BlockState state = stateDefinition.any().setValue(WATERLOGGED, false).setValue(CORE, false);
		for (BooleanProperty property : PROPERTY_BY_DIRECTION.values()) {
			state = state.setValue(property, false);
		}
		registerDefaultState(state);
	}

	public CableType type() {
		return type;
	}

	/** Whether the energy net may pass this cable in this state (a powered splitter cable does not). */
	public boolean conducts(BlockState state) {
		return true;
	}

	@Override
	public long lossMilli() {
		return type.lossMilli();
	}

	@Override
	public long capacity() {
		return type.capacity();
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(NORTH, EAST, SOUTH, WEST, UP, DOWN, WATERLOGGED, CORE);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		BlockState state = defaultBlockState().setValue(WATERLOGGED, level.getFluidState(pos).getType() == Fluids.WATER);
		for (Direction direction : Direction.values()) {
			state = state.setValue(PROPERTY_BY_DIRECTION.get(direction), connects(level, pos, direction));
		}
		return state;
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
			BlockPos neighborPos, BlockState neighborState, RandomSource random) {
		if (state.getValue(WATERLOGGED)) {
			ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
		}
		boolean connected = connects(level, pos, direction);
		if (connected != state.getValue(PROPERTY_BY_DIRECTION.get(direction)) && level instanceof Level real) {
			EnergyNets.markDirty(real);
		}
		return state.setValue(PROPERTY_BY_DIRECTION.get(direction), connected);
	}

	/** Cables connect to any cable and to any block offering energy on the touching face (ours or Team Reborn). */
	public static boolean connects(LevelReader level, BlockPos pos, Direction direction) {
		BlockPos neighbor = pos.relative(direction);
		BlockState neighborState = level.getBlockState(neighbor);
		if (neighborState.getBlock() instanceof CableBlock) {
			return true;
		}
		if (!(level instanceof Level real) || !neighborState.hasBlockEntity() && !(neighborState.getBlock() instanceof EnergyPort)) {
			return false;
		}
		Direction face = direction.getOpposite();
		if (EnergyApi.SINK.find(real, neighbor, face) != null || EnergyApi.SOURCE.find(real, neighbor, face) != null) {
			return true;
		}
		boolean ours = HeMiCraft.MOD_ID.equals(BuiltInRegistries.BLOCK.getKey(neighborState.getBlock()).getNamespace());
		return !ours && EnergyStorage.SIDED.find(real, neighbor, face) != null;
	}

	/** Red alloy wire used on an insulated cable lays a control core into it. */
	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (!stack.is(RedstoneContent.RED_ALLOY_WIRE.item()) || !type.canHaveCore() || state.getValue(CORE)) {
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}
		if (!level.isClientSide()) {
			level.setBlock(pos, state.setValue(CORE, true), Block.UPDATE_ALL);
			stack.consume(1, player);
		}
		BlockSounds.play(level, player, pos, BlockSoundSets.COPPER, BlockSoundSet::placeSound, 1.0F, 1.2F);
		return InteractionResult.SUCCESS;
	}

	/** Takes the core out again (sneak + wrench); the wire drops. */
	public static boolean removeCore(Level level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof CableBlock) || !state.getValue(CORE)) {
			return false;
		}
		if (!level.isClientSide()) {
			level.setBlock(pos, state.setValue(CORE, false), Block.UPDATE_ALL);
			Block.popResource(level, pos, new ItemStack(RedstoneContent.RED_ALLOY_WIRE.item()));
		}
		return true;
	}

	@Override
	protected void spawnAfterBreak(BlockState state, ServerLevel level, BlockPos pos, ItemStack tool, boolean dropExperience,
		@Nullable Entity breaker) {
		super.spawnAfterBreak(state, level, pos, tool, dropExperience, breaker);
		if (state.getValue(CORE)) {
			Block.popResource(level, pos, new ItemStack(RedstoneContent.RED_ALLOY_WIRE.item()));
		}
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		if (!oldState.is(state.getBlock()) || oldState.getValue(CORE) != state.getValue(CORE)) {
			ControlNets.changed(level, pos, state.getValue(CORE));
		}
		if (!oldState.is(state.getBlock())) {
			EnergyNets.markDirty(level);
			// Placed without a player (structures, commands): connect to what is already there.
			BlockState connected = state;
			for (Direction direction : Direction.values()) {
				connected = connected.setValue(PROPERTY_BY_DIRECTION.get(direction), connects(level, pos, direction));
			}
			if (connected != state) {
				level.setBlock(pos, connected, Block.UPDATE_CLIENTS);
			}
		}
	}

	@Override
	protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
		EnergyNets.markDirty(level);
		ControlNets.changed(level, pos, false);
	}

	@Override
	protected FluidState getFluidState(BlockState state) {
		return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource() : super.getFluidState(state);
	}

	@Override
	protected boolean isPathfindable(BlockState state, PathComputationType type) {
		return false;
	}
}

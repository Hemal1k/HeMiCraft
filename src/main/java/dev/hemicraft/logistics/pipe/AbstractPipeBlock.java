package dev.hemicraft.logistics.pipe;

import dev.hemicraft.logistics.terminal.TerminalBlock;
import dev.hemicraft.machine.SettingsCardItem;
import dev.hemicraft.api.energy.EnergyApi;
import dev.hemicraft.api.redstone.RedstoneInput;
import dev.hemicraft.automation.AutomationContent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import dev.hemicraft.core.item.WrenchItem;
import dev.hemicraft.energy.cable.CableBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import net.minecraft.world.level.block.sounds.BlockSoundSet;

/**
 * Shared behaviour of item and fluid pipes: six visual connection properties (also used by the block entities to
 * know where they may send things), waterlogging, the iron pipe's wrench and the filter screen.
 */
public abstract class AbstractPipeBlock extends PipeBlock implements EntityBlock, SimpleWaterloggedBlock {
	public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
	public static final EnumProperty<PipeGate> GATE = EnumProperty.create("gate", PipeGate.class);
	protected final PipeType type;

	protected AbstractPipeBlock(PipeType type, Properties properties) {
		super(8.0F, properties);
		this.type = type;
		BlockState state = stateDefinition.any().setValue(WATERLOGGED, false).setValue(GATE, PipeGate.NONE);
		for (BooleanProperty property : PROPERTY_BY_DIRECTION.values()) {
			state = state.setValue(property, false);
		}
		registerDefaultState(state);
	}

	public PipeType type() {
		return type;
	}

	/** Whether {@code other} is a pipe of the same transport kind (items with items, fluids with fluids). */
	protected abstract boolean sameKind(Block other);

	/** Whether the neighbouring block (not a pipe) offers storage of this pipe's kind on {@code face}. */
	protected abstract boolean hasStorage(Level level, BlockPos neighbor, Direction face);

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(NORTH, EAST, SOUTH, WEST, UP, DOWN, WATERLOGGED, GATE);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		return withConnections(defaultBlockState().setValue(WATERLOGGED, level.getFluidState(pos).getType() == Fluids.WATER), level, pos);
	}

	/** The pipe's own shape plus its facade plates. */
	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		VoxelShape shape = super.getShape(state, level, pos, context);
		return level.getBlockEntity(pos) instanceof PipeCovers.Holder holder ? holder.covers().withPlates(shape) : shape;
	}

	public BlockState withConnections(BlockState state, LevelReader level, BlockPos pos) {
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
		return state.setValue(PROPERTY_BY_DIRECTION.get(direction), connects(level, pos, direction));
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		if (!oldState.is(state.getBlock())) {
			// placed without a player (structures, commands, GameTests): connect to what is already there
			BlockState connected = withConnections(state, level, pos);
			if (connected != state) {
				level.setBlock(pos, connected, Block.UPDATE_CLIENTS);
			}
		}
	}

	/** Compatible pipes of the same kind, storages of that kind, and energy for extracting pipes. */
	public boolean connects(LevelReader level, BlockPos pos, Direction direction) {
		BlockPos neighbor = pos.relative(direction);
		BlockState neighborState = level.getBlockState(neighbor);
		if (neighborState.getBlock() instanceof AbstractPipeBlock other) {
			return sameKind(other) && type.connectsToPipe(other.type) && other.type.connectsToPipe(type)
				&& paintMatches(color(level, pos), color(level, neighbor));
		}
		if (!type.connectsToBlocks()) {
			return false;
		}
		if (type.extracts() && neighborState.getBlock() instanceof CableBlock) {
			return true;
		}
		if (!(level instanceof Level real) || !neighborState.hasBlockEntity()) {
			return false;
		}
		Direction face = direction.getOpposite();
		return hasStorage(real, neighbor, face) || neighborState.getBlock() instanceof TerminalBlock && this instanceof ItemPipeBlock || type.extracts() && EnergyApi.SOURCE.find(real, neighbor, face) != null;
	}

	/** Painted pipes connect to unpainted ones and to pipes of their own colour (ADR-0034). */
	private static boolean paintMatches(@Nullable DyeColor a, @Nullable DyeColor b) {
		return a == null || b == null || a == b;
	}

	private static @Nullable DyeColor color(BlockGetter level, BlockPos pos) {
		return level.getBlockEntity(pos) instanceof PipeCovers.Holder holder ? holder.covers().color() : null;
	}

	/** Recomputes the connections of the pipe at {@code pos} and of the pipes around it, after its paint changed. */
	public static void refreshConnections(Level level, BlockPos pos) {
		for (int i = -1; i < 6; i++) {
			BlockPos at = i < 0 ? pos : pos.relative(Direction.from3DDataValue(i));
			BlockState state = level.getBlockState(at);
			if (state.getBlock() instanceof AbstractPipeBlock pipe) {
				BlockState updated = pipe.withConnections(state, level, at);
				if (updated != state) {
					level.setBlock(at, updated, Block.UPDATE_ALL);
				}
			}
		}
	}

	/** Whether a valve gate holds this pipe closed (powered by redstone or a bundled cable). */
	public static boolean closed(Level level, BlockPos pos, BlockState state) {
		return state.hasProperty(GATE) && state.getValue(GATE) == PipeGate.VALVE && RedstoneInput.powered(level, pos);
	}

	/** A sensor gate's block entity updates its neighbours when this changes. */
	public interface Carrying {
		boolean carrying();
	}

	@Override
	protected boolean isSignalSource(BlockState state) {
		return state.getValue(GATE) == PipeGate.SENSOR;
	}

	@Override
	protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
		return state.getValue(GATE) == PipeGate.SENSOR && level.getBlockEntity(pos) instanceof Carrying pipe && pipe.carrying() ? 15 : 0;
	}

	/**
	 * A pipe gate item fits a gate (sensor first); the wrench switches sensor and valve, and with sneaking takes
	 * the gate off. Iron pipes: the wrench turns the output to the next connected side.
	 */
	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
			BlockHitResult hit) {
		if (level.getBlockEntity(pos) instanceof PipeCovers.Holder holder) {
			Block facade = stack.getItem() instanceof FacadeItem ? FacadeItem.block(stack) : null;
			Direction side = hit.getDirection();
			if (facade != null && holder.covers().facade(side) == null) {
				if (!level.isClientSide()) {
					holder.covers().setFacade(side, facade.defaultBlockState());
					if (!player.getAbilities().instabuild) {
						stack.shrink(1);
					}
				}
				BlockSoundSet sound = facade.defaultBlockState().getSounds(level);
				sound.placeSound().ifPresent(event -> level.playSound(player, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, event,
					SoundSource.BLOCKS, (sound.volume() + 1) / 2, sound.pitch() * 0.8F));
				return InteractionResult.SUCCESS;
			}
			if (stack.getItem() instanceof PaintbrushItem && this instanceof ItemPipeBlock) {
				DyeColor color = PaintbrushItem.color(stack);
				if (holder.covers().color() == color) {
					return InteractionResult.PASS;
				}
				if (!level.isClientSide()) {
					holder.covers().setColor(color);
					PaintbrushItem.wear(stack, player);
					refreshConnections(level, pos);
				}
				level.playSound(player, pos, SoundEvents.BRUSH_GENERIC, SoundSource.BLOCKS, 1.0F, 1.0F);
				return InteractionResult.SUCCESS;
			}
		}
		if (stack.getItem() instanceof SettingsCardItem) {
			return InteractionResult.PASS;
		}
		PipeGate gate = state.getValue(GATE);
		if (gate == PipeGate.NONE && stack.is(AutomationContent.PIPE_GATE)) {
			if (!level.isClientSide()) {
				level.setBlock(pos, state.setValue(GATE, PipeGate.SENSOR), Block.UPDATE_ALL);
				if (!player.getAbilities().instabuild) {
					stack.shrink(1);
				}
				player.sendOverlayMessage(Component.translatable(PipeGate.SENSOR.messageKey()));
			}
			level.playSound(player, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.8F, 1.0F);
			return InteractionResult.SUCCESS;
		}
		if (gate != PipeGate.NONE && WrenchItem.isWrench(stack)) {
			if (!level.isClientSide()) {
				PipeGate next = player.isShiftKeyDown() ? PipeGate.NONE : gate == PipeGate.SENSOR ? PipeGate.VALVE : PipeGate.SENSOR;
				level.setBlock(pos, state.setValue(GATE, next), Block.UPDATE_ALL);
				if (next == PipeGate.NONE) {
					Block.popResource(level, pos, new ItemStack(AutomationContent.PIPE_GATE));
				}
				player.sendOverlayMessage(Component.translatable(next.messageKey()));
			}
			level.playSound(player, pos, SoundEvents.ITEM_FRAME_ROTATE_ITEM, SoundSource.BLOCKS, 0.8F, 1.0F);
			return InteractionResult.SUCCESS;
		}
		if (type == PipeType.IRON && stack.getItem() instanceof WrenchItem) {
			if (!level.isClientSide() && level.getBlockEntity(pos) instanceof OutputSelectable pipe) {
				pipe.cycleOutput();
			}
			level.playSound(player, pos, SoundEvents.ITEM_FRAME_ROTATE_ITEM, SoundSource.BLOCKS, 0.8F, 1.0F);
			return InteractionResult.SUCCESS;
		}
		return InteractionResult.TRY_WITH_EMPTY_HAND;
	}

	/** Diamond and emerald pipes open their filter. */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		// sneaking with an empty hand takes off the facade that was clicked
		if (player.isShiftKeyDown() && level.getBlockEntity(pos) instanceof PipeCovers.Holder holder
			&& holder.covers().facade(hit.getDirection()) != null) {
			if (!level.isClientSide()) {
				ItemStack facade = holder.covers().facadeItem(hit.getDirection());
				holder.covers().setFacade(hit.getDirection(), null);
				player.getInventory().placeItemBackInInventory(facade, Prediction.SERVER_ONLY);
			}
			level.playSound(player, pos, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.8F, 1.0F);
			return InteractionResult.SUCCESS;
		}
		if (!type.hasFilter()) {
			return InteractionResult.PASS;
		}
		if (!level.isClientSide() && level.getBlockEntity(pos) instanceof MenuProvider menu) {
			player.openMenu(menu);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected FluidState getFluidState(BlockState state) {
		return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource() : super.getFluidState(state);
	}

	@Override
	protected boolean isPathfindable(BlockState state, PathComputationType type) {
		return false;
	}

	/** Block entity of a pipe with one selectable output side (iron pipes). */
	public interface OutputSelectable {
		void cycleOutput();
	}
}

package dev.hemicraft.machine;

import dev.hemicraft.redstone.tool.MultimeterItem;
import dev.hemicraft.logistics.pipe.PaintbrushItem;
import net.minecraft.world.entity.LivingEntity;
import dev.hemicraft.core.Protection;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import dev.hemicraft.core.item.WrenchItem;
import dev.hemicraft.energy.net.EnergyNets;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * Block of a {@link MachineBlockEntity} without orientation. {@link HorizontalMachineBlock} and
 * {@link DirectionalMachineBlock} add a facing. Any change of the facing re-wires the energy net, because faces decide
 * where energy goes in and out.
 */
public class MachineBlock extends BaseEntityBlock {
	private final Supplier<? extends BlockEntityType<? extends MachineBlockEntity>> type;
	private final BiFunction<BlockPos, BlockState, ? extends MachineBlockEntity> factory;

	public MachineBlock(Supplier<? extends BlockEntityType<? extends MachineBlockEntity>> type,
			BiFunction<BlockPos, BlockState, ? extends MachineBlockEntity> factory, Properties properties) {
		super(properties);
		this.type = type;
		this.factory = factory;
	}

	public BlockEntityType<? extends MachineBlockEntity> blockEntityType() {
		return type.get();
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return factory.apply(pos, state);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
		if (level.isClientSide() || blockEntityType != type.get()) {
			return null;
		}
		return (tickLevel, pos, tickState, blockEntity) -> ((MachineBlockEntity) blockEntity).serverTick((ServerLevel) tickLevel);
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
		super.setPlacedBy(level, pos, state, by, stack);
		Protection.placed(level, pos, by);
	}

	/** Wrenches and settings cards work on the machine instead of opening it. */
	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		return stack.getItem() instanceof WrenchItem || stack.getItem() instanceof SettingsCardItem || stack.getItem() instanceof PaintbrushItem
			|| stack.getItem() instanceof MultimeterItem ? InteractionResult.PASS : InteractionResult.TRY_WITH_EMPTY_HAND;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide() && level.getBlockEntity(pos) instanceof MachineBlockEntity machine) {
			player.openMenu(machine);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected boolean hasAnalogOutputSignal(BlockState state) {
		return true;
	}

	@Override
	protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
		return level.getBlockEntity(pos) instanceof MachineBlockEntity machine ? machine.comparatorLevel() : 0;
	}

	/** Whether the two states differ in a way that changes the energy faces. */
	protected boolean facingChanged(BlockState oldState, BlockState newState) {
		return false;
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		super.onPlace(state, level, pos, oldState, movedByPiston);
		if (!oldState.is(this) || facingChanged(oldState, state)) {
			EnergyNets.markDirty(level);
		}
	}

	@Override
	protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
		super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
		EnergyNets.markDirty(level);
	}
}

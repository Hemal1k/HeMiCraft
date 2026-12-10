package dev.hemicraft.automation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/** Uses the items in its nine slots on what is in front of it on a rising redstone edge (ADR-0017). */
public class DeployerBlock extends ActuatorBlock implements EntityBlock {
	public DeployerBlock(Properties properties) {
		super(properties);
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new DeployerBlockEntity(pos, state);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide() && level.getBlockEntity(pos) instanceof DeployerBlockEntity deployer) {
			player.openMenu(deployer);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected boolean hasAnalogOutputSignal(BlockState state) {
		return true;
	}

	@Override
	protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
		return level.getBlockEntity(pos) instanceof DeployerBlockEntity deployer
			? net.minecraft.world.inventory.AbstractContainerMenu.getRedstoneSignalFromContainer(deployer) : 0;
	}

	@Override
	protected void act(ServerLevel level, BlockPos pos, Direction facing) {
		if (level.getBlockEntity(pos) instanceof DeployerBlockEntity deployer) {
			deployer.deploy(level, facing);
		}
	}
}

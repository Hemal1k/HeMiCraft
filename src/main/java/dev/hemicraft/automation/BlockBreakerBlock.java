package dev.hemicraft.automation;

import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.EntityBlock;
import dev.hemicraft.core.Protection;
import dev.hemicraft.logistics.quarry.Drill;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Breaks the block in front of it on a rising redstone edge, with the quarry's drill (drops as a diamond pickaxe),
 * and hands the drops to the inventory or pipe behind it; anything left falls out of the back.
 */
public class BlockBreakerBlock extends ActuatorBlock implements EntityBlock {
	public BlockBreakerBlock(Properties properties) {
		super(properties);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new BlockBreakerBlockEntity(pos, state);
	}

	@Override
	protected void act(ServerLevel level, BlockPos pos, Direction facing) {
		BlockPos front = pos.relative(facing);
		BlockState target = level.getBlockState(front);
		if (!Drill.breakable(level, front, target) || !Protection.mayChange(level, level.getBlockEntity(pos), front)) {
			return;
		}
		List<ItemStack> drops = Drill.mine(level, front, target);
		for (ItemStack drop : drops) {
			Output.toBack(level, pos, facing, drop);
		}
	}
}

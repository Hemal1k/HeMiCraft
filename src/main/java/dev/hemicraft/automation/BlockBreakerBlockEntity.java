package dev.hemicraft.automation;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Only remembers who placed the block breaker ({@link dev.hemicraft.core.Protection}). */
public class BlockBreakerBlockEntity extends BlockEntity {
	public BlockBreakerBlockEntity(BlockPos pos, BlockState state) {
		super(AutomationContent.BLOCK_BREAKER_ENTITY, pos, state);
	}
}

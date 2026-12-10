package dev.hemicraft.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Sculk took half of the decoration time of new land near the deep dark: every vein asks for the blocks around a place
 * before it looks whether the place is solid rock. The answer is the same, only the order changes.
 */
@Mixin(targets = "net.minecraft.world.level.block.SculkVeinBlock$SculkVeinSpreaderConfig")
abstract class SculkVeinSpreaderMixin {
	@Inject(method = "stateCanBeReplaced", at = @At("HEAD"), cancellable = true)
	private void hemicraft$solidFirst(BlockGetter level, BlockPos source, BlockPos place, Direction face, BlockState existing,
			CallbackInfoReturnable<Boolean> result) {
		if (!existing.canBeReplaced() && !existing.isAir() && !existing.is(Blocks.SCULK_VEIN) && !existing.is(Blocks.WATER)) {
			result.setReturnValue(false);
		}
	}
}

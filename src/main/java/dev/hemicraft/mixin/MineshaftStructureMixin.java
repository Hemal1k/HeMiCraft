package dev.hemicraft.mixin;

import dev.hemicraft.worldgen.MineHeadPiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.structures.MineshaftStructure;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Mineshafts get a way in from the surface (ADR-0042). */
@Mixin(MineshaftStructure.class)
public abstract class MineshaftStructureMixin {
	@Shadow
	@Final
	private MineshaftStructure.Type type;

	@Inject(method = "generatePiecesAndAdjust", at = @At("RETURN"))
	private void hemicraft$addHead(StructurePiecesBuilder builder, Structure.GenerationContext context, CallbackInfoReturnable<Integer> info) {
		if (type == MineshaftStructure.Type.NORMAL) {
			MineHeadPiece.add(builder, context);
		}
	}
}

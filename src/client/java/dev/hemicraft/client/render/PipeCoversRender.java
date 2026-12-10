package dev.hemicraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.hemicraft.logistics.pipe.PipeCovers;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Draws a pipe's covers (ADR-0034): each facade is the real model of its block squeezed into a plate on that side, and
 * paint is a sleeve of the matching stained glass around the pipe's core.
 */
final class PipeCoversRender {
	private static final BlockDisplayContext CONTEXT = BlockDisplayContext.create();
	private static final float PLATE = (float) PipeCovers.THICKNESS;
	/** The sleeve sits just outside the 8-pixel pipe core. */
	private static final float SLEEVE_MIN = 3.9F / 16F;
	private static final float SLEEVE_SIZE = 8.2F / 16F;
	private static final BlockState[] GLASS = new BlockState[DyeColor.values().length];

	/** What one pipe's covers look like this frame. */
	static final class Look {
		final BlockModelRenderState[] facades = new BlockModelRenderState[6];
		final BlockModelRenderState paint = new BlockModelRenderState();

		Look() {
			for (int i = 0; i < 6; i++) {
				facades[i] = new BlockModelRenderState();
			}
		}
	}

	private PipeCoversRender() {
	}

	static void extract(BlockModelResolver resolver, PipeCovers covers, Look look) {
		for (Direction side : Direction.values()) {
			BlockModelRenderState model = look.facades[side.ordinal()];
			BlockState facade = covers.facade(side);
			if (facade == null) {
				model.clear();
			} else {
				resolver.update(model, facade, CONTEXT);
			}
		}
		DyeColor color = covers.color();
		if (color == null) {
			look.paint.clear();
		} else {
			resolver.update(look.paint, glass(color), CONTEXT);
		}
	}

	static void submit(Look look, PoseStack poseStack, SubmitNodeCollector collector, int light) {
		for (Direction side : Direction.values()) {
			BlockModelRenderState model = look.facades[side.ordinal()];
			if (model.isEmpty()) {
				continue;
			}
			poseStack.pushPose();
			// squeeze the whole block into the plate along the side's axis
			float sx = side.getAxis() == Direction.Axis.X ? PLATE : 1;
			float sy = side.getAxis() == Direction.Axis.Y ? PLATE : 1;
			float sz = side.getAxis() == Direction.Axis.Z ? PLATE : 1;
			poseStack.translate(side == Direction.EAST ? 1 - PLATE : 0, side == Direction.UP ? 1 - PLATE : 0, side == Direction.SOUTH ? 1 - PLATE : 0);
			poseStack.scale(sx, sy, sz);
			model.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, 0);
			poseStack.popPose();
		}
		if (!look.paint.isEmpty()) {
			poseStack.pushPose();
			poseStack.translate(SLEEVE_MIN, SLEEVE_MIN, SLEEVE_MIN);
			poseStack.scale(SLEEVE_SIZE, SLEEVE_SIZE, SLEEVE_SIZE);
			look.paint.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, 0);
			poseStack.popPose();
		}
	}

	private static BlockState glass(DyeColor color) {
		BlockState state = GLASS[color.ordinal()];
		if (state == null) {
			state = BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(color.getName() + "_stained_glass")).defaultBlockState();
			GLASS[color.ordinal()] = state;
		}
		return state;
	}
}

package dev.hemicraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.hemicraft.logistics.fluid.TankBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Draws a tank's fluid as a box inside the glass, as high as the tank is full. */
public final class TankRenderer implements BlockEntityRenderer<TankBlockEntity, TankRenderer.State> {
	private static final float INSET = 1.5F / 16F;

	public TankRenderer(BlockEntityRendererProvider.Context context) {
	}

	public static final class State extends BlockEntityRenderState {
		FluidBoxes.@Nullable Look look;
		float fill;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(TankBlockEntity tank, State state, float partialTicks, Vec3 cameraPosition,
			ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
		BlockEntityRenderer.super.extractRenderState(tank, state, partialTicks, cameraPosition, breakProgress);
		state.fill = tank.fill();
		state.look = state.fill <= 0 ? null : FluidBoxes.Look.of(tank.tank.variant, tank.getLevel(), tank.getBlockPos());
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.look != null) {
			float top = 0.01F + (1 - 0.02F) * state.fill;
			FluidBoxes.submit(poseStack, collector, state.look, state.lightCoords,
				new float[] {INSET, 0.01F, INSET, 1 - INSET, top, 1 - INSET});
		}
	}
}

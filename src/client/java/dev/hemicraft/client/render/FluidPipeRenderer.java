package dev.hemicraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.hemicraft.logistics.pipe.FluidPipeBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Draws the fluid inside a pipe: the core and every connected arm, filled from the bottom by how full the pipe is. */
public final class FluidPipeRenderer implements BlockEntityRenderer<FluidPipeBlockEntity, FluidPipeRenderer.State> {
	private static final float MIN = 5 / 16F;
	private static final float MAX = 11 / 16F;

	private final net.minecraft.client.renderer.block.BlockModelResolver blockModelResolver;

	public FluidPipeRenderer(BlockEntityRendererProvider.Context context) {
		this.blockModelResolver = context.blockModelResolver();
	}

	public static final class State extends BlockEntityRenderState {
		FluidBoxes.@Nullable Look look;
		final List<float[]> boxes = new ArrayList<>();
		final PipeCoversRender.Look covers = new PipeCoversRender.Look();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(FluidPipeBlockEntity pipe, State state, float partialTicks, Vec3 cameraPosition,
			ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
		BlockEntityRenderer.super.extractRenderState(pipe, state, partialTicks, cameraPosition, breakProgress);
		PipeCoversRender.extract(blockModelResolver, pipe.covers(), state.covers);
		state.boxes.clear();
		float fill = pipe.fill();
		state.look = fill <= 0 ? null : FluidBoxes.Look.of(pipe.tank().variant, pipe.getLevel(), pipe.getBlockPos());
		if (state.look == null) {
			return;
		}
		float top = MIN + (MAX - MIN) * Math.max(0.1F, fill);
		state.boxes.add(new float[] {MIN, MIN, MIN, MAX, top, MAX});
		for (Direction direction : Direction.values()) {
			if (!pipe.connected(direction)) {
				continue;
			}
			switch (direction) {
				case DOWN -> state.boxes.add(new float[] {MIN, 0, MIN, MAX, MIN, MAX});
				case UP -> state.boxes.add(new float[] {MIN, top, MIN, MAX, 1, MAX});
				case NORTH -> state.boxes.add(new float[] {MIN, MIN, 0, MAX, top, MIN});
				case SOUTH -> state.boxes.add(new float[] {MIN, MIN, MAX, MAX, top, 1});
				case WEST -> state.boxes.add(new float[] {0, MIN, MIN, MIN, top, MAX});
				case EAST -> state.boxes.add(new float[] {MAX, MIN, MIN, 1, top, MAX});
			}
		}
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		PipeCoversRender.submit(state.covers, poseStack, collector, state.lightCoords);
		if (state.look != null && !state.boxes.isEmpty()) {
			FluidBoxes.submit(poseStack, collector, state.look, state.lightCoords, state.boxes.toArray(float[][]::new));
		}
	}
}

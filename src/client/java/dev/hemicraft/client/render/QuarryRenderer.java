package dev.hemicraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.hemicraft.logistics.quarry.QuarryBlockEntity;
import dev.hemicraft.processing.ProcessingContent;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Draws the quarry's drill while it mines: two beams across the frame that cross above the drill, a shaft down from
 * the crossing and the drill head on top of the block being mined, textured like a machine casing (the head tinted
 * yellow). The head glides
 * towards the synced cursor so it moves smoothly although the server sends it only every few ticks.
 */
public final class QuarryRenderer implements BlockEntityRenderer<QuarryBlockEntity, QuarryRenderer.State> {
	/** How fast the drawn drill catches up with the real one (per second; higher is snappier). */
	private static final double EASING = 10.0;
	private static final float BEAM = 0.125F;
	private static final float SHAFT = 0.09F;
	private static final float HEAD = 0.25F;
	private static final int HEAD_TINT = 0xFFF0C040;

	public QuarryRenderer(BlockEntityRendererProvider.Context context) {
	}

	public static final class State extends BlockEntityRenderState {
		FluidBoxes.@Nullable Look look;
		FluidBoxes.@Nullable Look headLook;
		/** Frame outline relative to the quarry: min x, min z, max x, max z, y. */
		final float[] area = new float[5];
		/** Drill head centre x, bottom y, centre z relative to the quarry. */
		final float[] head = new float[3];
		int beamLight;
		int headLight;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(QuarryBlockEntity quarry, State state, float partialTicks, Vec3 cameraPosition,
			ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
		BlockEntityRenderer.super.extractRenderState(quarry, state, partialTicks, cameraPosition, breakProgress);
		BlockPos cursor = quarry.cursor();
		if (cursor == null || quarry.getLevel() == null) {
			state.look = null;
			quarry.shownDrill = null;
			return;
		}
		double[] shown = ease(quarry, cursor.getX() + 0.5, cursor.getY() + 1.0, cursor.getZ() + 0.5);
		BlockPos origin = quarry.getBlockPos();
		int[] area = quarry.area();
		state.area[0] = area[0] - origin.getX();
		state.area[1] = area[1] - origin.getZ();
		state.area[2] = area[2] - origin.getX();
		state.area[3] = area[3] - origin.getZ();
		state.area[4] = area[4] - origin.getY();
		state.head[0] = (float) (shown[0] - origin.getX());
		state.head[1] = (float) (shown[1] - origin.getY());
		state.head[2] = (float) (shown[2] - origin.getZ());
		// the quarry block is opaque (no light inside), so light the beams where they cross
		state.beamLight = LightCoordsUtil.getLightCoords(quarry.getLevel(), BlockPos.containing(shown[0], area[4], shown[2]));
		state.headLight = LightCoordsUtil.getLightCoords(quarry.getLevel(), BlockPos.containing(shown[0], shown[1], shown[2]));
		TextureAtlasSprite casing = Minecraft.getInstance().getModelManager().getBlockStateModelSet()
			.getParticleMaterial(ProcessingContent.MACHINE_CASING.defaultBlockState()).sprite();
		state.look = new FluidBoxes.Look(casing, 0xFFFFFFFF, false);
		state.headLook = new FluidBoxes.Look(casing, HEAD_TINT, false);
	}

	/** Moves the drawn drill a frame-rate independent step towards the target and returns it. */
	private static double[] ease(QuarryBlockEntity quarry, double x, double y, double z) {
		long now = System.nanoTime();
		double[] shown = quarry.shownDrill;
		if (shown == null) {
			shown = new double[] {x, y, z};
			quarry.shownDrill = shown;
		} else {
			double seconds = Math.min(0.25, (now - quarry.shownAt) / 1e9);
			double step = 1 - Math.exp(-EASING * seconds);
			shown[0] += (x - shown[0]) * step;
			shown[1] += (y - shown[1]) * step;
			shown[2] += (z - shown[2]) * step;
		}
		quarry.shownAt = now;
		return shown;
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.look == null || state.headLook == null) {
			return;
		}
		float[] a = state.area;
		float x = state.head[0];
		float bottom = state.head[1];
		float z = state.head[2];
		float beamY = a[4] + 0.5F;
		// the beam along z is a hair thinner so the two do not flicker where they cross
		FluidBoxes.submitTiled(poseStack, collector, state.look, state.beamLight,
			new float[] {a[0] + 0.5F, beamY - BEAM, z - BEAM, a[2] + 0.5F, beamY + BEAM, z + BEAM},
			new float[] {x - BEAM + 0.01F, beamY - BEAM + 0.01F, a[1] + 0.5F, x + BEAM - 0.01F, beamY + BEAM - 0.01F, a[3] + 0.5F},
			new float[] {x - 0.2F, beamY - 0.2F, z - 0.2F, x + 0.2F, beamY + 0.2F, z + 0.2F});
		float headTop = bottom + 2 * HEAD;
		if (headTop < beamY - 0.2F) {
			FluidBoxes.submitTiled(poseStack, collector, state.look, state.headLight,
				new float[] {x - SHAFT, headTop, z - SHAFT, x + SHAFT, beamY - 0.2F, z + SHAFT});
		}
		FluidBoxes.submitTiled(poseStack, collector, state.headLook, state.headLight,
			new float[] {x - HEAD, bottom, z - HEAD, x + HEAD, headTop, z + HEAD});
	}

	/** The drill reaches far from the quarry block, so it must not be culled with it. */
	@Override
	public boolean shouldRenderOffScreen() {
		return true;
	}

	@Override
	public int getViewDistance() {
		return 128;
	}
}

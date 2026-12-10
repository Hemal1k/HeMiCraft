package dev.hemicraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.hemicraft.logistics.pipe.PipeBlockEntity;
import dev.hemicraft.logistics.pipe.TravellingItem;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Draws the items travelling through a pipe, interpolated between ticks. */
public final class PipeItemRenderer implements BlockEntityRenderer<PipeBlockEntity, PipeItemRenderer.State> {
	private static final float SCALE = 0.35F;
	private final ItemModelResolver itemModelResolver;
	private final net.minecraft.client.renderer.block.BlockModelResolver blockModelResolver;

	public PipeItemRenderer(BlockEntityRendererProvider.Context context) {
		this.itemModelResolver = context.itemModelResolver();
		this.blockModelResolver = context.blockModelResolver();
	}

	public static final class State extends BlockEntityRenderState {
		final List<ItemStackRenderState> models = new ArrayList<>();
		final List<Vec3> positions = new ArrayList<>();
		final PipeCoversRender.Look covers = new PipeCoversRender.Look();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(PipeBlockEntity pipe, State state, float partialTicks, Vec3 cameraPosition,
			ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
		BlockEntityRenderer.super.extractRenderState(pipe, state, partialTicks, cameraPosition, breakProgress);
		PipeCoversRender.extract(blockModelResolver, pipe.covers(), state.covers);
		state.models.clear();
		state.positions.clear();
		int seed = (int) pipe.getBlockPos().asLong();
		for (TravellingItem item : pipe.items()) {
			float limit = item.to == null ? 0.5F : 1.0F;
			float extra = Math.max(0.0F, Math.min(item.speed * partialTicks, limit - item.progress));
			ItemStackRenderState model = new ItemStackRenderState();
			itemModelResolver.updateForTopItem(model, item.stack, ItemDisplayContext.GROUND, pipe.getLevel(), null, seed);
			state.models.add(model);
			state.positions.add(item.position(extra));
		}
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		PipeCoversRender.submit(state.covers, poseStack, collector, state.lightCoords);
		for (int i = 0; i < state.models.size(); i++) {
			ItemStackRenderState model = state.models.get(i);
			if (model.isEmpty()) {
				continue;
			}
			Vec3 at = state.positions.get(i);
			poseStack.pushPose();
			poseStack.translate(at.x, at.y - 0.1, at.z);
			poseStack.scale(SCALE * 2, SCALE * 2, SCALE * 2);
			model.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			poseStack.popPose();
		}
	}
}

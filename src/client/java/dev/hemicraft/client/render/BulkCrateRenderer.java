package dev.hemicraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.hemicraft.logistics.storage.BulkCrateBlock;
import dev.hemicraft.logistics.storage.BulkCrateBlockEntity;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Shows what is in a bulk crate and how much of it on the front. */
public final class BulkCrateRenderer implements BlockEntityRenderer<BulkCrateBlockEntity, BulkCrateRenderer.State> {
	private final ItemModelResolver items;
	private final Font font;

	public BulkCrateRenderer(BlockEntityRendererProvider.Context context) {
		this.items = context.itemModelResolver();
		this.font = context.font();
	}

	public static final class State extends BlockEntityRenderState {
		final ItemStackRenderState item = new ItemStackRenderState();
		FormattedCharSequence count = FormattedCharSequence.EMPTY;
		Direction facing = Direction.NORTH;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(BulkCrateBlockEntity crate, State state, float partialTicks, Vec3 cameraPosition,
			ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
		BlockEntityRenderer.super.extractRenderState(crate, state, partialTicks, cameraPosition, breakProgress);
		state.facing = crate.getBlockState().getValue(BulkCrateBlock.FACING);
		state.item.clear();
		if (crate.storage.amount > 0 && crate.getLevel() != null) {
			items.updateForTopItem(state.item, crate.storage.variant.toStack(), ItemDisplayContext.GUI, crate.getLevel(), null, 0);
			state.count = Component.literal(Long.toString(crate.storage.amount)).getVisualOrderText();
			state.lightCoords = LightCoordsUtil.getLightCoords(crate.getLevel(), crate.getBlockPos().relative(state.facing));
		}
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.item.isEmpty()) {
			return;
		}
		pose.pushPose();
		pose.translate(0.5F, 0.5F, 0.5F);
		pose.rotateDegrees(Axis.YP, -state.facing.toYRot());
		pose.translate(0, 0, 0.5F);
		pose.pushPose();
		pose.translate(0, 0.07F, 0.002F);
		pose.scale(0.42F, 0.42F, 0.001F); // flat, as in the inventory
		state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
		pose.popPose();
		pose.translate(0, -0.2F, 0.004F);
		float scale = 0.0155F;
		pose.scale(scale, -scale, scale);
		collector.submitText(pose, -font.width(state.count) / 2F, 0, state.count, false, Font.DisplayMode.POLYGON_OFFSET, state.lightCoords,
			0xFFF0F0F0, 0, 0);
		pose.popPose();
	}
}

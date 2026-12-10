package dev.hemicraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.transfer.v1.client.fluid.FluidVariantRendering;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** Draws axis-aligned boxes textured with a sprite: a fluid's still sprite (pipe and tank contents) or a block's (quarry drill). */
final class FluidBoxes {
	private FluidBoxes() {
	}

	/** Sprite, tint and light of a fluid, looked up once per frame while extracting the render state. */
	record Look(TextureAtlasSprite sprite, int color, boolean glows) {
		static @Nullable Look of(FluidVariant variant, @Nullable Level level, BlockPos pos) {
			if (variant.isBlank()) {
				return null;
			}
			TextureAtlasSprite sprite = Minecraft.getInstance().getModelManager().getFluidStateModelSet()
				.get(variant.getFluid().defaultFluidState()).stillMaterial().sprite();
			int color = level instanceof BlockAndTintGetter tint ? FluidVariantRendering.getColor(variant, tint, pos) : FluidVariantRendering.getColor(variant);
			return new Look(sprite, 0xFF000000 | color, variant.getFluid().defaultFluidState().createLegacyBlock().getLightEmission() > 0);
		}
	}

	static void submit(PoseStack poseStack, SubmitNodeCollector collector, Look look, int light, float[]... boxes) {
		int packed = look.glows() ? LightCoordsUtil.FULL_BRIGHT : light;
		collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(look.sprite().atlasLocation()), (pose, buffer) -> {
			for (float[] box : boxes) {
				box(pose, buffer, look, packed, 0, 0, 0, box[0], box[1], box[2], box[3], box[4], box[5]);
			}
		});
	}

	/**
	 * Like {@link #submit} for boxes longer than a block: each box is cut at block boundaries and every piece gets the
	 * whole sprite, so the texture repeats instead of running into the neighbouring sprites of the atlas.
	 */
	static void submitTiled(PoseStack poseStack, SubmitNodeCollector collector, Look look, int light, float[]... boxes) {
		int packed = look.glows() ? LightCoordsUtil.FULL_BRIGHT : light;
		collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(look.sprite().atlasLocation()), (pose, buffer) -> {
			for (float[] box : boxes) {
				for (float x = box[0]; x < box[3]; x = cut(x)) {
					for (float y = box[1]; y < box[4]; y = cut(y)) {
						for (float z = box[2]; z < box[5]; z = cut(z)) {
							float ox = (float) Math.floor(x), oy = (float) Math.floor(y), oz = (float) Math.floor(z);
							box(pose, buffer, look, packed, ox, oy, oz, x, y, z, Math.min(box[3], ox + 1), Math.min(box[4], oy + 1),
								Math.min(box[5], oz + 1));
						}
					}
				}
			}
		});
	}

	/** The next block boundary after {@code value}. */
	private static float cut(float value) {
		return (float) Math.floor(value) + 1;
	}

	/** One box; u/v follow the position inside the block at {@code ox, oy, oz} so the texture is not stretched. */
	private static void box(PoseStack.Pose pose, VertexConsumer buffer, Look look, int light, float ox, float oy, float oz, float x0, float y0,
			float z0, float x1, float y1, float z1) {
		TextureAtlasSprite s = look.sprite();
		int c = look.color();
		float u0 = s.getU(x0 - ox), u1 = s.getU(x1 - ox), v0 = s.getV(z0 - oz), v1 = s.getV(z1 - oz);
		quad(pose, buffer, c, light, 0, 1, 0, x0, y1, z0, u0, v0, x0, y1, z1, u0, v1, x1, y1, z1, u1, v1, x1, y1, z0, u1, v0);
		quad(pose, buffer, c, light, 0, -1, 0, x0, y0, z0, u0, v0, x1, y0, z0, u1, v0, x1, y0, z1, u1, v1, x0, y0, z1, u0, v1);
		float vy0 = s.getV(1 - (y1 - oy)), vy1 = s.getV(1 - (y0 - oy));
		quad(pose, buffer, c, light, 0, 0, -1, x0, y0, z0, u0, vy1, x0, y1, z0, u0, vy0, x1, y1, z0, u1, vy0, x1, y0, z0, u1, vy1);
		quad(pose, buffer, c, light, 0, 0, 1, x1, y0, z1, u1, vy1, x1, y1, z1, u1, vy0, x0, y1, z1, u0, vy0, x0, y0, z1, u0, vy1);
		float uz0 = s.getU(z0 - oz), uz1 = s.getU(z1 - oz);
		quad(pose, buffer, c, light, -1, 0, 0, x0, y0, z1, uz1, vy1, x0, y1, z1, uz1, vy0, x0, y1, z0, uz0, vy0, x0, y0, z0, uz0, vy1);
		quad(pose, buffer, c, light, 1, 0, 0, x1, y0, z0, uz0, vy1, x1, y1, z0, uz0, vy0, x1, y1, z1, uz1, vy0, x1, y0, z1, uz1, vy1);
	}

	private static void quad(PoseStack.Pose pose, VertexConsumer buffer, int color, int light, float nx, float ny, float nz, float... v) {
		for (int i = 0; i < 4; i++) {
			int o = i * 5;
			buffer.addVertex(pose, v[o], v[o + 1], v[o + 2]).setColor(color).setUv(v[o + 3], v[o + 4]).setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(light).setNormal(pose, nx, ny, nz);
		}
	}
}

package dev.hemicraft.client.map;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

/**
 * An image kept in memory with a GPU texture registered under an id, uploaded on demand (what {@code DynamicTexture}
 * did before 26.4; built like the vanilla map textures). Client thread only.
 */
final class ImageTexture {
	private final Identifier id;
	private final NativeImage pixels;
	private final TextureResources resources;

	ImageTexture(Identifier id, int width, int height) {
		this.id = id;
		pixels = new NativeImage(width, height, true);
		GpuDevice device = RenderSystem.getDevice();
		GpuTexture texture = device.createTexture(id::toString, 5, GpuFormat.RGBA8_UNORM, width, height, 1, 1);
		resources = new TextureResources(texture, device.createTextureView(texture), RenderSystem.getSamplerCache().getRepeat(FilterMode.NEAREST));
		Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(resources));
	}

	NativeImage getPixels() {
		return pixels;
	}

	void upload() {
		pixels.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), resources.texture());
	}

	void close() {
		Minecraft.getInstance().getTextureManager().release(id);
		resources.close();
		pixels.close();
	}
}

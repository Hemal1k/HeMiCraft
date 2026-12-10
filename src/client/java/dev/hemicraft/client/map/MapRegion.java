package dev.hemicraft.client.map;

import com.mojang.blaze3d.platform.NativeImage;
import dev.hemicraft.HeMiCraft;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** 256 × 256 blocks of one map layer, one pixel per block. Client thread only. */
final class MapRegion {
	static final int SIZE = 256;
	private static int nextId;

	final Identifier texture = HeMiCraft.id("map/" + nextId++);
	private final DynamicTexture image;
	private boolean upload = true;
	private boolean unsaved;

	MapRegion() {
		image = new DynamicTexture(texture::toString, SIZE, SIZE, true);
		Minecraft.getInstance().getTextureManager().register(texture, image);
	}

	int get(int x, int z) {
		return image.getPixels().getPixel(x & SIZE - 1, z & SIZE - 1);
	}

	void set(int x, int z, int color) {
		int px = x & SIZE - 1;
		int pz = z & SIZE - 1;
		if (image.getPixels().getPixel(px, pz) != color) {
			image.getPixels().setPixel(px, pz, color);
			upload = true;
			unsaved = true;
		}
	}

	/** Fills what is still unknown from the saved map. */
	void merge(NativeImage saved) {
		if (saved.getWidth() != SIZE || saved.getHeight() != SIZE) {
			return;
		}
		for (int z = 0; z < SIZE; z++) {
			for (int x = 0; x < SIZE; x++) {
				if (image.getPixels().getPixel(x, z) == 0) {
					image.getPixels().setPixel(x, z, saved.getPixel(x, z));
				}
			}
		}
		upload = true;
	}

	/** The texture to draw, up to date. */
	Identifier ready() {
		if (upload) {
			image.upload();
			upload = false;
		}
		return texture;
	}

	/** A copy to write to disk, or null if nothing changed since the last one. */
	NativeImage snapshot() {
		if (!unsaved) {
			return null;
		}
		unsaved = false;
		NativeImage copy = new NativeImage(SIZE, SIZE, false);
		copy.copyFrom(image.getPixels());
		return copy;
	}

	void close() {
		Minecraft.getInstance().getTextureManager().release(texture);
	}
}

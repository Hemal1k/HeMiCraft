package dev.hemicraft.client.texture;

import dev.hemicraft.HeMiCraft;
import dev.hemicraft.client.ClientConfig;
import dev.hemicraft.datagen.HCTextureProvider;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.IoSupplier;
import org.jspecify.annotations.Nullable;

/**
 * Resource pack compatibility (ADR-0012, ADR-0027): most of our textures are vanilla textures recoloured. At every
 * client resource reload this repaints them from the vanilla textures of the <em>active</em> packs (Faithful 32x, any
 * other style) at the packs' resolution, and slots the result in right above the mod's own resources: textures in the
 * jar stay the fallback and resource packs that retexture our blocks directly still win.
 */
public final class TextureRegenerator {
	private static final String VANILLA_PACK = "vanilla";
	private static final int MAX_RESOLUTION = 512;
	/** Textures a restyling pack is expected to replace; packs without any of them leave our textures alone. */
	private static final List<String> PROBES = List.of("block/stone", "block/iron_block", "item/iron_ingot", "block/oak_planks");

	private TextureRegenerator() {
	}

	/** Returns {@code packs} with the generated pack inserted, or {@code packs} unchanged when nothing is to be done. */
	public static List<PackResources> inject(List<PackResources> packs) {
		if (!ClientConfig.get().regenerateTextures || packs.stream().anyMatch(p -> p.packId().equals(GeneratedTexturePack.ID))) {
			return packs;
		}
		int modPack = -1;
		for (int i = 0; i < packs.size(); i++) {
			if (packs.get(i).getNamespaces(PackType.CLIENT_RESOURCES).contains(HeMiCraft.MOD_ID)) {
				modPack = i;
				break;
			}
		}
		boolean restyled = packs.stream().anyMatch(p -> !p.packId().equals(VANILLA_PACK)
			&& p.getNamespaces(PackType.CLIENT_RESOURCES).contains(Identifier.DEFAULT_NAMESPACE)
			&& PROBES.stream().anyMatch(probe -> p.getResource(PackType.CLIENT_RESOURCES, texture(probe)) != null));
		if (modPack < 0 || !restyled) {
			return packs; // vanilla textures only: the jar already holds exactly what we would paint
		}
		try {
			long start = System.nanoTime();
			Map<String, BufferedImage> cache = new HashMap<>();
			java.util.function.Function<String, BufferedImage> source = path -> cache.computeIfAbsent(path, p -> read(packs, p));
			int resolution = resolution(source);
			Map<String, byte[]> files = HCTextureProvider.paintAll(resolution, source,
				(path, e) -> HeMiCraft.LOGGER.warn("Could not repaint {}, keeping the built-in texture", path, e));
			GeneratedTexturePack pack = new GeneratedTexturePack(files);
			List<PackResources> out = new ArrayList<>(packs);
			out.add(modPack + 1, pack);
			HeMiCraft.LOGGER.info("Repainted {} textures at {}x for the active resource packs in {} ms", pack.size(), resolution,
				(System.nanoTime() - start) / 1_000_000);
			return out;
		} catch (RuntimeException | LinkageError e) {
			HeMiCraft.LOGGER.error("Texture repainting failed, using the built-in textures", e);
			return packs;
		}
	}

	/** The resolution of the active stone and iron block textures, a multiple of 16. */
	private static int resolution(java.util.function.Function<String, BufferedImage> source) {
		int width = 16;
		for (String probe : List.of("block/stone", "block/iron_block")) {
			BufferedImage image = source.apply(probe);
			if (image != null) {
				width = Math.max(width, image.getWidth());
			}
		}
		return Math.min(MAX_RESOLUTION, width / 16 * 16);
	}

	private static Identifier texture(String path) {
		return Identifier.withDefaultNamespace("textures/" + path + ".png");
	}

	/** The texture from the highest pack that has it (packs are listed lowest first). */
	private static @Nullable BufferedImage read(List<PackResources> packs, String path) {
		Identifier id = texture(path);
		for (int i = packs.size() - 1; i >= 0; i--) {
			IoSupplier<InputStream> resource = packs.get(i).getResource(PackType.CLIENT_RESOURCES, id);
			if (resource != null) {
				try (InputStream in = resource.get()) {
					BufferedImage image = HCTextureProvider.readPng(in);
					if (image != null) {
						return image;
					}
				} catch (IOException e) {
					HeMiCraft.LOGGER.warn("Cannot read {} from pack {}", id, packs.get(i).packId(), e);
				}
			}
		}
		return null;
	}
}

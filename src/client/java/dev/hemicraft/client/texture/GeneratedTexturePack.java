package dev.hemicraft.client.texture;

import dev.hemicraft.HeMiCraft;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.MetadataSectionType;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import org.jspecify.annotations.Nullable;

/** In-memory client pack holding the textures repainted from the active resource packs (ADR-0027). */
final class GeneratedTexturePack implements PackResources {
	static final String ID = HeMiCraft.MOD_ID + "_generated_textures";
	private static final PackLocationInfo LOCATION = new PackLocationInfo(ID, Component.literal("HeMiCraft textures"),
		PackSource.BUILT_IN, Optional.empty());

	/** Paths below {@code assets/hemicraft/}, e.g. {@code textures/block/tin_ore.png}. */
	private final Map<String, byte[]> files;

	GeneratedTexturePack(Map<String, byte[]> files) {
		this.files = Map.copyOf(files);
	}

	@Override
	public @Nullable IoSupplier<InputStream> getRootResource(String... path) {
		return null;
	}

	@Override
	public @Nullable IoSupplier<InputStream> getResource(PackType type, Identifier id) {
		if (type != PackType.CLIENT_RESOURCES || !id.getNamespace().equals(HeMiCraft.MOD_ID)) {
			return null;
		}
		byte[] data = files.get(id.getPath());
		return data == null ? null : () -> new ByteArrayInputStream(data);
	}

	@Override
	public void listResources(PackType type, String namespace, String path, ResourceOutput output) {
		if (type != PackType.CLIENT_RESOURCES || !namespace.equals(HeMiCraft.MOD_ID)) {
			return;
		}
		String prefix = path.endsWith("/") ? path : path + "/";
		files.forEach((file, data) -> {
			if (file.startsWith(prefix)) {
				output.accept(Identifier.fromNamespaceAndPath(namespace, file), () -> new ByteArrayInputStream(data));
			}
		});
	}

	@Override
	public Set<String> getNamespaces(PackType type) {
		return type == PackType.CLIENT_RESOURCES ? Set.of(HeMiCraft.MOD_ID) : Set.of();
	}

	@Override
	public <T> @Nullable T getMetadataSection(MetadataSectionType<T> type) {
		return null;
	}

	@Override
	public PackLocationInfo location() {
		return LOCATION;
	}

	@Override
	public void close() {
	}

	int size() {
		return files.size();
	}
}

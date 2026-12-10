package dev.hemicraft.datagen.ruins;

import com.google.common.hash.Hashing;
import dev.hemicraft.village.Engineer;
import dev.hemicraft.worldgen.RuinKind;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.Identifier;

/** Writes the structure templates of the ruins. */
public final class RuinTemplateProvider implements DataProvider {
	private final PackOutput.PathProvider paths;

	public RuinTemplateProvider(FabricPackOutput output) {
		paths = output.createPathProvider(PackOutput.Target.DATA_PACK, "structure");
	}

	@Override
	public CompletableFuture<?> run(CachedOutput cache) {
		return CompletableFuture.runAsync(() -> {
			for (RuinKind kind : RuinKind.values()) {
				for (int variant = 0; variant < RuinKind.VARIANTS; variant++) {
					write(cache, kind.template(variant), RuinPlans.draw(kind, variant));
				}
			}
			Engineer.VILLAGES.forEach(village -> write(cache, Engineer.workshop(village), VillagePlans.workshop(village)));
			RuinPieces.pools().values().forEach(pieces -> pieces.forEach(piece -> {
				for (int variant = 0; variant < RuinPieces.VARIANTS; variant++) {
					write(cache, piece.template(variant), piece.draw(variant));
				}
			}));
		});
	}

	private void write(CachedOutput cache, Identifier id, Plan plan) {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		Path path = paths.file(id, "nbt");
		try {
			NbtIo.writeCompressed(plan.save(), bytes);
			cache.writeIfNeeded(path, bytes.toByteArray(), Hashing.sha1().hashBytes(bytes.toByteArray()));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	@Override
	public String getName() {
		return "HeMiCraft ruins";
	}
}

package dev.hemicraft.gametest;

import dev.hemicraft.client.ClientConfig;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.server.packs.repository.PackRepository;

/**
 * Runs first: keeps the minimap out of the screenshots of the other tests. With the environment variable
 * {@value #PACK_VARIABLE} (path of a zip) all tests run with that resource pack; the wiki's pictures are made this way.
 */
public final class SetupClientGameTest implements FabricClientGameTest {
	static final String PACK_VARIABLE = "HC_TEST_PACK";

	@Override
	public void runTest(ClientGameTestContext context) {
		ClientConfig.get().map.minimap = false;
		String zip = System.getenv(PACK_VARIABLE);
		if (zip == null || zip.isEmpty()) {
			return;
		}
		Path folder = context.computeOnClient(client -> client.getResourcePackDirectory());
		try {
			Files.createDirectories(folder);
			Files.copy(Path.of(zip), folder.resolve("test.zip"), StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		AtomicReference<CompletableFuture<Void>> future = new AtomicReference<>();
		context.runOnClient(client -> {
			PackRepository repository = client.getResourcePackRepository();
			repository.reload();
			List<String> ids = new ArrayList<>(repository.getSelectedIds());
			ids.add("file/test.zip");
			repository.setSelected(ids);
			if (!repository.getSelectedIds().contains("file/test.zip")) {
				throw new AssertionError("the resource pack cannot be used: " + zip);
			}
			future.set(client.reloadResourcePacks());
		});
		context.waitFor(client -> future.get().isDone(), 2400);
		hud(context, false);
	}

	/** The pictures for the wiki are taken without the hand and the hotbar, except where they are the subject. */
	static void hud(ClientGameTestContext context, boolean visible) {
		context.runOnClient(client -> {
			if (client.gui.hud.isHidden() == visible) {
				client.gui.hud.toggle();
			}
		});
	}

	/** A screenshot; with a resource pack it is one for the wiki and large enough for that. */
	static void shot(ClientGameTestContext context, String name) {
		if (System.getenv(PACK_VARIABLE) == null) {
			context.takeScreenshot(name);
		} else {
			shot(context, name, 2560, 1440);
		}
	}

	static void shot(ClientGameTestContext context, String name, int width, int height) {
		// the whole window, so that open screens are laid out anew; every test starts with a small one
		int[] before = context.computeOnClient(client -> new int[] {client.getWindow().getScreenWidth(), client.getWindow().getScreenHeight()});
		context.getInput().resizeWindow(width, height);
		context.waitTicks(3);
		context.takeScreenshot(name);
		context.getInput().resizeWindow(before[0], before[1]);
		context.waitTick();
	}
}

package dev.hemicraft.gametest;

import dev.hemicraft.HeMiCraft;
import dev.hemicraft.datagen.HCTextureProvider;
import dev.hemicraft.materials.Materials;
import dev.hemicraft.machine.recipe.MachineRecipeKind;
import dev.hemicraft.processing.ProcessingContent;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.world.level.block.Block;

/**
 * Runtime texture repainting (ADR-0027). First, painting at 32x from 2x-upscaled vanilla textures must give exactly
 * the 2x-upscaled 16x textures (no painter is tied to 16 pixels). Then a 32x test resource pack is enabled and our
 * textures must come out at 32x; screenshot {@code texture_pack_32x} shows them in the world.
 */
public final class TexturePackClientGameTest implements FabricClientGameTest {
	private static final String PACK = "ui_test_32x";

	@Override
	@SuppressWarnings("try")
	public void runTest(ClientGameTestContext context) {
		if (System.getenv(SetupClientGameTest.PACK_VARIABLE) != null) {
			return; // that pack brings its own textures
		}
		paintersScale();
		Path pack = context.computeOnClient(client -> client.getResourcePackDirectory()).resolve(PACK);
		writeTestPack(pack);
		List<String> before = context.computeOnClient(client -> new ArrayList<>(client.getResourcePackRepository().getSelectedIds()));
		reload(context, before, true);
		try {
			int width = context.computeOnClient(client -> client.getResourceManager()
				.getResource(HeMiCraft.id("textures/block/machine_casing.png"))
				.map(TexturePackClientGameTest::width).orElse(-1));
			if (width != 32) {
				throw new AssertionError("machine casing should be repainted at 32x with the test pack, is " + width);
			}
			try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
				context.waitFor(client -> client.level != null && client.player != null);
				context.waitTicks(5);
				singleplayer.getServer().runOnServer(server -> {
					ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
					ServerLevel level = player.level();
					BlockPos front = player.blockPosition().relative(player.getDirection(), 3);
					Block[] blocks = {ProcessingContent.MACHINE_CASING,
						ProcessingContent.RECIPE_MACHINES.get(MachineRecipeKind.MACERATING).block(), Materials.TIN.ore};
					for (int i = 0; i < blocks.length; i++) {
						level.setBlockAndUpdate(front.relative(player.getDirection().getClockWise(), i - 1).above(), blocks[i].defaultBlockState());
					}
				});
				context.waitTicks(20);
				SetupClientGameTest.shot(context, "texture_pack_32x");
			}
		} finally {
			reload(context, before, false);
		}
		int restored = context.computeOnClient(client -> client.getResourceManager()
			.getResource(HeMiCraft.id("textures/block/machine_casing.png"))
			.map(TexturePackClientGameTest::width).orElse(-1));
		if (restored != 16) {
			throw new AssertionError("without the pack the casing should be the 16x jar texture again, is " + restored);
		}
	}

	private static void reload(ClientGameTestContext context, List<String> selected, boolean withPack) {
		AtomicReference<CompletableFuture<Void>> future = new AtomicReference<>();
		context.runOnClient(client -> {
			PackRepository repository = client.getResourcePackRepository();
			repository.reload();
			List<String> ids = new ArrayList<>(selected);
			if (withPack) {
				ids.add("file/" + PACK);
			}
			repository.setSelected(ids);
			future.set(client.reloadResourcePacks());
		});
		context.waitFor(client -> future.get().isDone(), 1200);
		context.waitTicks(5);
	}

	private static int width(net.minecraft.server.packs.resources.Resource resource) {
		try (InputStream in = resource.open()) {
			return ImageIO.read(in).getWidth();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/** Every texture painted at 32x from 2x-upscaled sources equals the 16x texture upscaled 2x. */
	private static void paintersScale() {
		Map<String, byte[]> small = HCTextureProvider.paintAll(16, TexturePackClientGameTest::vanilla, TexturePackClientGameTest::fail);
		Map<String, byte[]> large = HCTextureProvider.paintAll(32, path -> upscale(vanilla(path)), TexturePackClientGameTest::fail);
		if (small.size() != large.size() || small.size() < 100) {
			throw new AssertionError("texture counts differ: " + small.size() + " vs " + large.size());
		}
		List<String> wrong = new ArrayList<>();
		for (Map.Entry<String, byte[]> entry : small.entrySet()) {
			if (!entry.getKey().endsWith(".png")) {
				continue;
			}
			BufferedImage a = decode(entry.getValue());
			BufferedImage b = decode(large.get(entry.getKey()));
			if (b.getWidth() != a.getWidth() * 2 || b.getHeight() != a.getHeight() * 2 || !matches(a, b)) {
				wrong.add(entry.getKey());
			}
		}
		if (!wrong.isEmpty()) {
			throw new AssertionError(wrong.size() + " textures do not scale: " + wrong.subList(0, Math.min(10, wrong.size())));
		}
	}

	private static boolean matches(BufferedImage a, BufferedImage b) {
		for (int y = 0; y < b.getHeight(); y++) {
			for (int x = 0; x < b.getWidth(); x++) {
				if (b.getRGB(x, y) != a.getRGB(x / 2, y / 2)) {
					return false;
				}
			}
		}
		return true;
	}

	private static void fail(String path, Exception e) {
		throw new AssertionError("could not paint " + path, e);
	}

	private static BufferedImage decode(byte[] data) {
		try {
			return ImageIO.read(new ByteArrayInputStream(data));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static BufferedImage vanilla(String path) {
		String resource = "assets/minecraft/textures/" + path + ".png";
		try (InputStream in = TexturePackClientGameTest.class.getClassLoader().getResourceAsStream(resource)) {
			return in == null ? null : ImageIO.read(in);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static BufferedImage upscale(BufferedImage image) {
		if (image == null) {
			return null;
		}
		BufferedImage out = new BufferedImage(image.getWidth() * 2, image.getHeight() * 2, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < out.getHeight(); y++) {
			for (int x = 0; x < out.getWidth(); x++) {
				out.setRGB(x, y, image.getRGB(x / 2, y / 2));
			}
		}
		return out;
	}

	/** A 32x pack replacing a few vanilla textures with checkered versions, so the extra detail is visible. */
	private static void writeTestPack(Path pack) {
		try {
			Files.createDirectories(pack.resolve("assets/minecraft/textures/block"));
			Files.writeString(pack.resolve("pack.mcmeta"),
				"{\"pack\":{\"description\":\"HeMiCraft test 32x\",\"min_format\":97,\"max_format\":97}}", StandardCharsets.UTF_8);
			for (String texture : List.of("block/iron_block", "block/stone")) {
				BufferedImage image = upscale(vanilla(texture));
				for (int y = 0; y < image.getHeight(); y++) {
					for (int x = 0; x < image.getWidth(); x++) {
						if ((x + y) % 2 == 0) {
							int argb = image.getRGB(x, y);
							int r = Math.min(255, ((argb >> 16) & 0xFF) + 40);
							int g = Math.min(255, ((argb >> 8) & 0xFF) + 40);
							int b = Math.min(255, (argb & 0xFF) + 40);
							image.setRGB(x, y, (argb & 0xFF000000) | r << 16 | g << 8 | b);
						}
					}
				}
				ImageIO.write(image, "png", pack.resolve("assets/minecraft/textures/" + texture + ".png").toFile());
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}

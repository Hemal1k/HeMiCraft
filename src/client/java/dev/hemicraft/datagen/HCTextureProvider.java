package dev.hemicraft.datagen;

import com.google.common.hash.Hashing;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.util.CommonColors;

/**
 * Generates placeholder textures (ADR-0006 addendum). Most are vanilla textures recoloured by luminance into a
 * material palette (vanilla assets are read from the game jar at datagen time, nothing vanilla is checked in by hand);
 * plates, gears and tools are drawn procedurally. Hand-made art can replace any file later.
 */
public final class HCTextureProvider implements DataProvider {
	private final PackOutput.PathProvider blockPath;
	private final PackOutput.PathProvider itemPath;
	private final PackOutput.PathProvider professionTexturePath;
	private final PackOutput.PathProvider equipmentTexturePath;
	private final PackOutput.PathProvider equipmentAssetPath;
	private final Map<String, BufferedImage> vanillaCache = new LinkedHashMap<>();
	/** Reads a whole vanilla texture ({@code block/stone}) or returns null; the classpath in datagen, the packs at runtime. */
	private final java.util.function.Function<String, BufferedImage> source;
	/**
	 * Image pixels per pixel of the 16 x 16 design grid: 1 in datagen, 2 for a 32x resource pack and so on (ADR-0027).
	 * Painters draw on the 16 grid with {@link #put}; textures read from packs keep their own detail.
	 */
	private static int scale = 1;

	public HCTextureProvider(FabricPackOutput output) {
		this.blockPath = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "textures/block");
		this.itemPath = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "textures/item");
		this.professionTexturePath = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "textures/entity/villager/profession");
		this.equipmentTexturePath = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "textures/entity/equipment");
		this.equipmentAssetPath = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "equipment");
		this.source = HCTextureProvider::classpathTexture;
	}

	private HCTextureProvider(java.util.function.Function<String, BufferedImage> source) {
		this.blockPath = null;
		this.itemPath = null;
		this.professionTexturePath = null;
		this.equipmentTexturePath = null;
		this.equipmentAssetPath = null;
		this.source = source;
	}

	/**
	 * Runtime regeneration (ADR-0012, ADR-0027): paints every block and item texture at {@code resolution} (a multiple
	 * of 16) from the vanilla textures {@code source} returns. Keys are paths below {@code assets/hemicraft/}
	 * ({@code textures/block/x.png} and their {@code .png.mcmeta}). A texture that fails to paint is left out, so
	 * the one in the jar stays in use.
	 */
	public static synchronized Map<String, byte[]> paintAll(int resolution, java.util.function.Function<String, BufferedImage> source,
			java.util.function.BiConsumer<String, Exception> onError) {
		Map<String, byte[]> out = new LinkedHashMap<>();
		scale = Math.max(1, resolution / 16);
		try {
			HCTextureProvider provider = new HCTextureProvider(source);
			for (Job job : provider.jobs()) {
				String path = "textures/" + (job.block() ? "block/" : "item/") + job.name() + ".png";
				try {
					ByteArrayOutputStream bytes = new ByteArrayOutputStream();
					ImageIO.write(job.painter().paint(), "png", bytes);
					out.put(path, bytes.toByteArray());
					if (job.mcmeta() != null) {
						out.put(path + ".mcmeta", job.mcmeta().getBytes(java.nio.charset.StandardCharsets.UTF_8));
					}
				} catch (IOException | RuntimeException e) {
					onError.accept(path, e);
				}
			}
		} finally {
			scale = 1;
		}
		return out;
	}

	private static @org.jspecify.annotations.Nullable BufferedImage classpathTexture(String path) {
		String resource = "assets/minecraft/textures/" + path + ".png";
		try (InputStream in = HCTextureProvider.class.getClassLoader().getResourceAsStream(resource)) {
			return in == null ? null : readPng(in);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/**
	 * Reads a PNG with the colours the game shows. Greyscale files (vanilla stone, cobblestone, ...) have to be read sample
	 * by sample: {@code getRGB} treats their grey as linear and returns a much lighter colour.
	 */
	public static @org.jspecify.annotations.Nullable BufferedImage readPng(InputStream in) throws IOException {
		BufferedImage image = ImageIO.read(in);
		if (image == null || image.getColorModel() instanceof java.awt.image.IndexColorModel
			|| image.getColorModel().getColorSpace().getType() != java.awt.color.ColorSpace.TYPE_GRAY) {
			return image;
		}
		java.awt.image.Raster raster = image.getRaster();
		double max = (1 << image.getColorModel().getComponentSize(0)) - 1;
		boolean alpha = raster.getNumBands() > 1;
		BufferedImage out = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++) {
				int grey = (int) Math.round(raster.getSample(x, y, 0) * 255 / max);
				int a = alpha ? (int) Math.round(raster.getSample(x, y, 1) * 255 / max) : 255;
				out.setRGB(x, y, a << 24 | grey << 16 | grey << 8 | grey);
			}
		}
		return out;
	}

	@Override
	public String getName() {
		return "HeMiCraft textures";
	}

	// ---------------------------------------------------------------- palettes (dark -> light)

	static final int[] TIN = {0x5a6470, 0x8a98a6, 0xc8d2dc, 0xeef3f7};
	static final int[] SILVER = {0x6a7a8c, 0xa9b8c8, 0xdfe8f0, 0xffffff};
	static final int[] LEAD = {0x2e2c3c, 0x4c4a62, 0x76749a, 0xa3a2c4};
	static final int[] URANIUM = {0x2f4a1e, 0x4f7a2c, 0x7fbf3f, 0xc4f07a};
	static final int[] BRONZE = {0x5c3416, 0x9a5a26, 0xd08a42, 0xf2c27a};
	static final int[] REFINED_IRON = {0x4a4e55, 0x7e848c, 0xb9bec4, 0xe6e9ec};
	static final int[] COPPER = {0x6b3a1f, 0xb4643a, 0xe39a6a, 0xfbd0ac};
	static final int[] IRON = {0x5e5e5e, 0x9a9a9a, 0xd0d0d0, 0xffffff};
	static final int[] GOLD = {0x7a5a00, 0xc99a14, 0xf5d548, 0xfff8b0};
	static final int[] RUBY = {0x5a0010, 0xa3102a, 0xe8344c, 0xff9aa8};
	static final int[] SAPPHIRE = {0x0a1a5a, 0x1a3ca8, 0x3a72e8, 0xa8c8ff};
	static final int[] PERIDOT = {0x2a4a08, 0x4f8a14, 0x86c83a, 0xcdf59a};
	static final int[] ELECTROTINE = {0x0a2a5a, 0x1a5ab0, 0x3aa0f0, 0xb0e8ff};
	static final int[] RED_ALLOY = {0x4a0000, 0x8a1010, 0xd03020, 0xff8070};
	static final int[] COAL = {0x111111, 0x262626, 0x3d3d3d, 0x5a5a5a};
	static final int[] DIAMOND = {0x0e5a5a, 0x2aa6a0, 0x6fe6dc, 0xd8fffb};
	static final int[] SULFUR = {0x7a6a1e, 0xb89e2c, 0xe0cc4a, 0xfaf0a0};
	static final int[] OBSIDIAN = {0x0c0814, 0x1e1430, 0x3b2a5c, 0x6a5296};
	static final int[] LAPIS = {0x0e1f5a, 0x1d3a9a, 0x3a62d0, 0x8aa8f0};
	static final int[] SILICON = {0x2a2a32, 0x4a4a58, 0x7a7a8c, 0xb8b8cc};
	/** Project Red's warm cream marble. */
	static final int[] MARBLE = {0xa99e90, 0xc9bfb1, 0xd8cec0, 0xebe4d8};
	static final int[] BASALT = {0x262828, 0x333635, 0x3e4241, 0x545957};
	static final int[] RESIN = {0x5a3000, 0xa06010, 0xe0a030, 0xffe080};
	static final int[] DRY_RESIN = {0x3a2410, 0x5a3a1a, 0x7a5228, 0x94683a};
	static final int[] RUBBER = {0x141414, 0x262626, 0x3a3a3a, 0x555555};
	static final int[] RUBBER_BARK = {0x5e5951, 0x6d685f, 0x7c766c, 0x8d877b};
	static final int[] LICHEN = {0x7f8273, 0x8f9282, 0x9fa290, 0xb1b3a0};
	static final int[] RUBBER_WOOD = {0x8a7f52, 0xa89c66, 0xc2b67c, 0xd8cd97};
	static final int[] RUBBER_LEAVES = {0x14300f, 0x24501b, 0x3c7a2a, 0x7cb35a};
	/** Grey like the game's leaves: the biome's foliage colour tints them, a little darker than oak. */
	static final int[] RUBBER_LEAVES_GREY = {0x262626, 0x434343, 0x787878, 0xbcbcbc};
	static final int[] WOOD = {0x4a3418, 0x7a5a30, 0xa8844c, 0xc9a66b};
	static final int[] STONE = {0x4a4a4a, 0x6e6e6e, 0x8f8f8f, 0xb0b0b0};
	static final int[] ENERGIZED = {0x6a5000, 0xb08a10, 0xf0d040, 0xfff4a0};

	// ---------------------------------------------------------------- texture list

	private record Job(boolean block, String name, Painter painter, @org.jspecify.annotations.Nullable String mcmeta) {
		Job(boolean block, String name, Painter painter) {
			this(block, name, painter, null);
		}
	}

	@FunctionalInterface
	private interface Painter {
		BufferedImage paint();
	}

	private List<Job> jobs() {
		List<Job> jobs = new ArrayList<>();
		metal(jobs, "tin", TIN, true, true, true, true, true, true);
		metal(jobs, "silver", SILVER, true, true, true, true, true, false);
		metal(jobs, "lead", LEAD, true, true, true, true, true, false);
		metal(jobs, "uranium", URANIUM, true, true, true, false, true, false);
		metal(jobs, "bronze", BRONZE, false, true, true, true, true, true);
		jobs.add(item("refined_iron_ingot", () -> recolor("item/iron_ingot", REFINED_IRON)));
		jobs.add(block("refined_iron_block", () -> recolor("block/iron_block", REFINED_IRON)));
		jobs.add(item("refined_iron_plate", () -> plate(REFINED_IRON)));
		for (Object[] vanilla : new Object[][] {{"copper", COPPER, false}, {"iron", IRON, true}, {"gold", GOLD, true}}) {
			String id = (String) vanilla[0];
			int[] palette = (int[]) vanilla[1];
			jobs.add(item(id + "_dust", () -> recolor("item/glowstone_dust", palette)));
			jobs.add(item(id + "_plate", () -> plate(palette)));
			oreSteps(jobs, id, palette);
			if ((boolean) vanilla[2]) {
				jobs.add(item(id + "_gear", () -> gear(palette)));
			}
		}
		jobs.add(item("coal_dust", () -> recolor("item/glowstone_dust", COAL)));
		jobs.add(item("coal_ball", () -> recolor("item/slime_ball", COAL)));
		jobs.add(item("compressed_coal_ball", () -> recolor("item/snowball", COAL)));
		jobs.add(item("coal_chunk", () -> recolor("item/raw_iron", COAL)));
		jobs.add(item("diamond_dust", () -> recolor("item/glowstone_dust", DIAMOND)));
		jobs.add(item("sulfur_dust", () -> recolor("item/glowstone_dust", SULFUR)));
		jobs.add(item("obsidian_dust", () -> recolor("item/glowstone_dust", OBSIDIAN)));
		jobs.add(item("lapis_dust", () -> recolor("item/glowstone_dust", LAPIS)));
		jobs.add(item("wooden_gear", () -> gear(WOOD)));
		jobs.add(item("stone_gear", () -> gear(STONE)));
		jobs.add(item("diamond_gear", () -> gear(DIAMOND)));

		gem(jobs, "ruby", RUBY, "item/diamond");
		gem(jobs, "sapphire", SAPPHIRE, "item/diamond");
		gem(jobs, "peridot", PERIDOT, "item/emerald");

		jobs.add(block("electrotine_ore", () -> ore("block/stone", "block/redstone_ore", ELECTROTINE)));
		jobs.add(block("deepslate_electrotine_ore", () -> ore("block/deepslate", "block/deepslate_redstone_ore", ELECTROTINE)));
		jobs.add(item("electrotine_dust", () -> recolor("item/redstone", ELECTROTINE)));
		jobs.add(item("electrotine_ingot", () -> recolor("item/iron_ingot", ELECTROTINE)));
		jobs.add(block("electrotine_block", () -> recolor("block/redstone_block", ELECTROTINE)));
		jobs.add(item("electrotine_alloy_compound", () -> recolor("item/gunpowder", ELECTROTINE)));
		jobs.add(item("red_alloy_compound", () -> recolor("item/gunpowder", RED_ALLOY)));
		jobs.add(item("red_alloy_ingot", () -> recolor("item/iron_ingot", RED_ALLOY)));
		jobs.add(item("silicon_compound", () -> recolor("item/gunpowder", SILICON)));
		jobs.add(item("silicon_boule", () -> boule(SILICON_SHINE)));
		jobs.add(item("silicon", () -> wafer(SILICON_SHINE)));
		jobs.add(item("infused_silicon_compound", () -> recolor("item/gunpowder", RED_ALLOY)));
		jobs.add(item("infused_silicon", () -> wafer(RED_ALLOY)));
		jobs.add(item("energized_silicon_compound", () -> recolor("item/gunpowder", ENERGIZED)));
		jobs.add(item("energized_silicon", () -> wafer(ENERGIZED)));

		jobs.add(block("rubber_log", this::rubberBark));
		jobs.add(block("rubber_log_top", this::rubberLogTop));
		jobs.add(block("rubber_log_resin_wet", () -> tappedLog(RESIN, true)));
		jobs.add(block("rubber_log_resin_dry", () -> tappedLog(DRY_RESIN, false)));
		jobs.add(block("stripped_rubber_log", () -> recolor("block/stripped_cherry_log", RUBBER_WOOD)));
		jobs.add(block("stripped_rubber_log_top", () -> recolor("block/stripped_cherry_log_top", RUBBER_WOOD)));
		jobs.add(block("rubber_planks", () -> recolor("block/pale_oak_planks", RUBBER_WOOD)));
		jobs.add(block("rubber_leaves", HCTextureProvider::rubberLeaves));
		jobs.add(block("rubber_sapling", this::rubberSapling));
		jobs.add(block("rubber_door_top", () -> recolor("block/pale_oak_door_top", RUBBER_WOOD)));
		jobs.add(block("rubber_door_bottom", () -> recolor("block/pale_oak_door_bottom", RUBBER_WOOD)));
		jobs.add(item("rubber_door", () -> recolor("item/pale_oak_door", RUBBER_WOOD)));
		jobs.add(block("rubber_trapdoor", () -> recolor("block/pale_oak_trapdoor", RUBBER_WOOD)));
		jobs.add(block("rubber_shelf", () -> recolorLarge("block/pale_oak_shelf", 2, RUBBER_WOOD)));
		jobs.add(item("sticky_resin", HCTextureProvider::resin));
		jobs.add(item("rubber", HCTextureProvider::rubber));

		jobs.add(block("marble", HCTextureProvider::marble));
		jobs.add(block("marble_bricks", () -> bricks(marble(), MARBLE, 0x6f665a)));
		jobs.add(block("volcanic_basalt", HCTextureProvider::basalt));
		jobs.add(block("volcanic_basalt_cobble", () -> recolor("block/cobblestone", BASALT)));
		jobs.add(block("volcanic_basalt_bricks", () -> bricks(basalt(), BASALT, 0x191b1b)));
		for (dev.hemicraft.materials.BasaltOres.Ore ore : dev.hemicraft.materials.BasaltOres.all()) {
			jobs.add(block(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(ore.block()).getPath(), () -> ore(basalt(), ore.donor(), ore.palette())));
		}

		jobs.add(item("treetap", this::treetap));
		jobs.add(item("forge_hammer", this::forgeHammer));
		jobs.add(item("wrench", this::wrench));
		jobs.add(block("rusty_plating", HCTextureProvider::corrugated));
		jobs.add(block("derelict_machine", () -> derelict(casing())));
		energy(jobs);
		machines(jobs);
		logistics(jobs);
		redstone(jobs);
		jobs.add(block("pipe_gate_sensor", () -> pipeGate(RED_ALLOY)));
		jobs.add(block("pipe_gate_valve", () -> pipeGate(SAPPHIRE)));
		jobs.add(item("pipe_gate", HCTextureProvider::pipeGateItem));
		jobs.add(block("automation_side", () -> bordered(casing(), RED_ALLOY, 0.45)));
		jobs.add(block("block_breaker_front", () -> breakerFront(bordered(casing(), RED_ALLOY, 0.45))));
		jobs.add(block("deployer_front", () -> bordered(recolorGreys("block/dropper_front", CASING), RED_ALLOY, 0.45)));
		jobs.add(block("storage_terminal_front", () -> terminalFront(casing())));
		jobs.add(block("energy_monitor_front", () -> monitorFront(casing())));
		jobs.add(block("motion_frame", HCTextureProvider::frameLattice));
		electricTools(jobs);
		components(jobs);
		nuclear(jobs);
		jobs.add(block("teleporter", this::teleporterPad));
		jobs.add(item("frequency_transmitter", HCTextureProvider::transmitter));
		jobs.add(item("engineers_manual", () -> recolorGreys("item/book", LAPIS)));
		armor(jobs);
		jobs.add(block("frame_motor_side", () -> bordered(casing(), WOOD, 0.55)));
		jobs.add(block("frame_motor_front", () -> motorFront(bordered(casing(), WOOD, 0.55))));
		return jobs;
	}

	// ---------------------------------------------------------------- energy (Phase 4)

	static final int[] CASING = {0x3a3e44, 0x5e646c, 0x8e959e, 0xb8bec6};
	static final int[] CREATIVE = {0x3a0a4a, 0x6a1a8a, 0xa840d0, 0xe8a0ff};
	static final int[] CRYSTAL = {0x0a3a5a, 0x1a7ab0, 0x40c0f0, 0xc0f4ff};
	static final int[] MFSU = {0x101820, 0x243444, 0x3c5670, 0x6a8aa8};
	static final int[] GLASS_FIBRE = {0x8090a0, 0xb0c0d0, 0xe0e8f0, 0xffffff};
	static final int[] SOLAR = {0x061030, 0x0c2060, 0x1a3c9a, 0x3a6ad0};

	private void energy(List<Job> jobs) {
		jobs.add(block("tin_cable", () -> cable(TIN, false)));
		jobs.add(block("copper_cable", () -> cable(COPPER, false)));
		jobs.add(block("insulated_copper_cable", () -> cable(COPPER, true)));
		jobs.add(block("gold_cable", () -> cable(GOLD, false)));
		jobs.add(block("insulated_gold_cable", () -> cable(GOLD, true)));
		jobs.add(block("hv_cable", () -> cable(REFINED_IRON, false)));
		jobs.add(block("insulated_hv_cable", () -> cable(REFINED_IRON, true)));
		jobs.add(block("glass_fibre_cable", () -> cable(GLASS_FIBRE, false)));
		jobs.add(block("insulated_copper_cable_core", () -> cored(cable(COPPER, true))));
		jobs.add(block("insulated_gold_cable_core", () -> cored(cable(GOLD, true))));
		jobs.add(block("insulated_hv_cable_core", () -> cored(cable(REFINED_IRON, true))));
		jobs.add(block("glass_fibre_cable_core", () -> cored(cable(GLASS_FIBRE, false))));

		jobs.add(block("machine_side", this::casing));
		jobs.add(block("machine_top", () -> bordered(casing(), CASING, 0.85)));
		jobs.add(block("machine_bottom", () -> bordered(casing(), CASING, 0.15)));
		jobs.add(block("generator_front", () -> recolorGreys("block/furnace_front", CASING)));
		jobs.add(block("generator_front_active", () -> recolorGreys("block/furnace_front_on", CASING)));
		jobs.add(block("geothermal_generator_front", () -> recolorGreys("block/blast_furnace_front", CASING)));
		jobs.add(block("geothermal_generator_front_active", () -> recolorGreys("block/blast_furnace_front_on", CASING)));
		jobs.add(block("solar_panel_top", HCTextureProvider::solarTop));
		jobs.add(block("water_mill_side", () -> paddles(casing(), SAPPHIRE)));
		jobs.add(block("wind_mill_side", () -> rotor(casing(), IRON)));
		jobs.add(block("creative_generator", () -> bordered(recolor("block/iron_block", CREATIVE), CREATIVE, 0.9)));

		storage(jobs, "batbox", () -> recolor("block/oak_planks", WOOD));
		storage(jobs, "cesu", () -> bordered(recolor("block/iron_block", BRONZE), BRONZE, 0.2));
		storage(jobs, "mfe", () -> bordered(recolor("block/iron_block", IRON), IRON, 0.25));
		storage(jobs, "mfsu", () -> bordered(recolor("block/iron_block", MFSU), MFSU, 0.8));
		transformer(jobs, "lv", () -> recolor("block/oak_planks", WOOD));
		transformer(jobs, "mv", () -> bordered(casing(), COPPER, 0.6));
		transformer(jobs, "hv", () -> bordered(casing(), GOLD, 0.6));
		transformer(jobs, "ev", () -> bordered(casing(), MFSU, 0.4));

		jobs.add(item("re_battery", () -> battery(TIN, COPPER)));
		jobs.add(item("advanced_re_battery", () -> battery(BRONZE, GOLD)));
		jobs.add(item("energy_crystal", () -> recolor("item/diamond", CRYSTAL)));
		jobs.add(item("lapotron_crystal", () -> recolor("item/diamond", LAPIS)));
	}

	private void storage(List<Job> jobs, String id, Painter side) {
		jobs.add(block(id + "_side", side));
		jobs.add(block(id + "_front", () -> outputPort(side.paint(), false)));
	}

	private void transformer(List<Job> jobs, String id, Painter side) {
		jobs.add(block(id + "_transformer_side", () -> outputPort(side.paint(), true)));
		jobs.add(block(id + "_transformer_front", () -> highVoltagePort(side.paint())));
	}

	/** Pipe gate band: a gold frame with a coloured lamp (red sensor, blue valve). */
	private static BufferedImage pipeGate(int[] lamp) {
		BufferedImage image = blank();
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				boolean frame = x <= 4 || x >= 11 || y <= 4 || y >= 11;
				boolean edge = x == 3 || x == 12 || y == 3 || y == 12;
				put(image, x, y, frame ? GOLD : lamp, frame ? (edge ? 0.3 : 0.65) : 0.75);
			}
		}
		return image;
	}

	private static BufferedImage pipeGateItem() {
		BufferedImage image = blank();
		for (int y = 3; y <= 12; y++) {
			for (int x = 3; x <= 12; x++) {
				boolean corner = (x == 3 || x == 12) && (y == 3 || y == 12);
				if (corner) {
					continue;
				}
				boolean edge = x == 3 || x == 12 || y == 3 || y == 12;
				boolean centre = x >= 6 && x <= 9 && y >= 6 && y <= 9;
				put(image, x, y, centre ? RED_ALLOY : GOLD, centre ? 0.7 : edge ? 0.3 : 0.65);
			}
		}
		put(image, 6, 6, RED_ALLOY, 0.95);
		return image;
	}

	/** Frame: a wooden lattice with an empty centre and diagonal braces, see-through between the bars. */
	private static BufferedImage frameLattice() {
		BufferedImage image = blank();
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				boolean border = x <= 1 || x >= 14 || y <= 1 || y >= 14;
				boolean brace = Math.abs(x - y) <= 0 || Math.abs(x + y - 15) <= 0;
				if (border) {
					boolean edge = x == 0 || x == 15 || y == 0 || y == 15;
					put(image, x, y, WOOD, edge ? 0.35 : 0.7 + ((x * 3 + y * 5) % 3) * 0.05);
				} else if (brace) {
					put(image, x, y, WOOD, 0.55);
				}
			}
		}
		return image;
	}

	/** Frame motor front: a brass push plate around a red alloy hub. */
	private static BufferedImage motorFront(BufferedImage casing) {
		for (int y = 3; y <= 12; y++) {
			for (int x = 3; x <= 12; x++) {
				put(casing, x, y, GOLD, x == 3 || x == 12 || y == 3 || y == 12 ? 0.35 : 0.6);
			}
		}
		for (int y = 6; y <= 9; y++) {
			for (int x = 6; x <= 9; x++) {
				put(casing, x, y, RED_ALLOY, x == 6 || y == 6 ? 0.85 : 0.6);
			}
		}
		return casing;
	}

	/** A dark screen with two lines. */
	/** Storage terminal: a screen full of small coloured things. */
	private static BufferedImage terminalFront(BufferedImage casing) {
		int[] things = {0xFFE76624, 0xFF56A8FF, 0xFFE8C84A, 0xFF5FC26B, 0xFFD8DDE0, 0xFFC0574F, 0xFF8E7BE0, 0xFF3FB8AF};
		for (int y = 2; y <= 12; y++) {
			for (int x = 2; x <= 13; x++) {
				boolean edge = x == 2 || x == 13 || y == 2 || y == 12;
				boolean thing = (x - 3) % 3 != 2 && (y - 3) % 3 != 2 && x < 13;
				int which = (x - 3) / 3 + (y - 3) / 3 * 4;
				set(casing, x, y, edge ? 0xFF2A2E33 : thing && which != 10 && which != 11 ? things[which * 5 % 8] : 0xFF14191D);
			}
		}
		return casing;
	}

	private static BufferedImage monitorFront(BufferedImage casing) {
		int[] produced = {8, 7, 7, 6, 6, 5, 6, 5, 4, 4};
		int[] consumed = {10, 10, 9, 9, 10, 9, 8, 8, 9, 8};
		for (int y = 2; y <= 12; y++) {
			for (int x = 2; x <= 13; x++) {
				boolean edge = x == 2 || x == 13 || y == 2 || y == 12;
				set(casing, x, y, edge ? 0xFF2A2E33 : y % 3 == 0 ? 0xFF1C2329 : 0xFF14191D);
			}
		}
		for (int i = 0; i < produced.length; i++) {
			set(casing, i + 3, consumed[i], 0xFFE76624);
			set(casing, i + 3, produced[i], 0xFF56A8FF);
		}
		return casing;
	}

	/** Block breaker: a dark opening with a steel blade cross. */
	private static BufferedImage breakerFront(BufferedImage casing) {
		for (int y = 3; y <= 12; y++) {
			for (int x = 3; x <= 12; x++) {
				put(casing, x, y, CASING, 0.05);
			}
		}
		for (int i = 3; i <= 12; i++) {
			put(casing, i, i, IRON, 0.85);
			put(casing, 15 - i, i, IRON, 0.85);
			put(casing, i, 7, IRON, 0.6);
			put(casing, i, 8, IRON, 0.6);
		}
		return casing;
	}

	private BufferedImage casing() {
		return recolor("block/iron_block", CASING);
	}

	/** Recolours only the grey pixels, so fire and glowing parts of a vanilla texture keep their colour. */
	private BufferedImage recolorGreys(String vanillaPath, int[] palette) {
		BufferedImage source = vanilla(vanillaPath);
		boolean[][] mask = new boolean[source.getWidth()][source.getHeight()];
		for (int y = 0; y < source.getHeight(); y++) {
			for (int x = 0; x < source.getWidth(); x++) {
				int argb = source.getRGB(x, y);
				mask[x][y] = (argb >>> 24) > 0 && saturation(argb) < 40;
			}
		}
		return recolor(source, palette, mask);
	}

	/** A one-pixel frame of the given palette shade. */
	private static BufferedImage bordered(BufferedImage image, int[] palette, double shade) {
		for (int i = 0; i < 16; i++) {
			put(image, i, 0, palette, shade);
			put(image, i, 15, palette, shade);
			put(image, 0, i, palette, shade);
			put(image, 15, i, palette, shade);
		}
		return image;
	}

	/**
	 * Bare cable: twisted metal strands; insulated cable: matte rubber with a spiral marker in the colour of its metal; glass
	 * fibre: pale glass with bright fibres. The patterns run diagonally, so they look the same on every face of an arm.
	 */
	static BufferedImage cable(int[] metal, boolean insulated) {
		BufferedImage image = blank();
		boolean glass = metal == GLASS_FIBRE;
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				double grain = ((x * 73 + y * 151) % 17) / 17.0 - 0.5;
				int strand = (x + y) % 4;
				if (glass) {
					boolean fibre = (x + y) % 3 == 0;
					boolean spark = fibre && (x * 5 + y) % 13 == 0;
					put(image, x, y, metal, spark ? 1.0 : fibre ? 0.75 : 0.4);
				} else if (insulated) {
					int marker = (x + y) % 8;
					if (marker == 0) {
						put(image, x, y, metal, 0.75);
					} else if (marker == 1) {
						put(image, x, y, metal, 0.25);
					} else {
						put(image, x, y, RUBBER, 0.35 + grain * 0.18 + (marker == 7 ? -0.15 : 0));
					}
				} else {
					double t = switch (strand) {
						case 0 -> 0.12;
						case 1 -> 0.5;
						case 2 -> 0.85;
						default -> 0.62;
					};
					put(image, x, y, metal, t + grain * 0.08);
				}
			}
		}
		return image;
	}

	/** A cable with a control core: a red alloy stripe between the metal ones (ADR-0066). */
	static BufferedImage cored(BufferedImage cable) {
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				if ((x + y) % 8 == 4) {
					put(cable, x, y, RED_ALLOY, 0.75);
				}
			}
		}
		return cable;
	}

	/** Output face of storage blocks (one square socket) and the low-voltage faces of transformers (small socket). */
	private static BufferedImage outputPort(BufferedImage side, boolean small) {
		int from = small ? 6 : 5;
		int to = small ? 9 : 10;
		for (int y = from; y <= to; y++) {
			for (int x = from; x <= to; x++) {
				boolean edge = x == from || y == from || x == to || y == to;
				boolean shadow = x == from || y == from;
				put(side, x, y, edge ? IRON : COAL, edge ? (shadow ? 0.2 : 0.9) : 0.2);
			}
		}
		return side;
	}

	/** High-voltage face of transformers: three sockets in a row. */
	private static BufferedImage highVoltagePort(BufferedImage side) {
		for (int socket = 0; socket < 3; socket++) {
			int x0 = 2 + socket * 5;
			for (int y = 6; y <= 9; y++) {
				for (int x = x0; x <= x0 + 2; x++) {
					boolean shadow = y == 6 || x == x0;
					put(side, x, y, shadow ? COAL : GOLD, shadow ? 0.1 : 0.6);
				}
			}
		}
		return side;
	}

	private static BufferedImage solarTop() {
		BufferedImage image = blank();
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				if (x % 5 == 0 || y % 5 == 0) {
					put(image, x, y, SILVER, 0.5);
				} else {
					put(image, x, y, SOLAR, 0.4 + ((x % 5) + (y % 5)) * 0.06);
				}
			}
		}
		return image;
	}

	/** Water mill: four paddles around a hub. */
	private static BufferedImage paddles(BufferedImage casing, int[] palette) {
		for (int i = 2; i <= 13; i++) {
			put(casing, i, 7, palette, 0.6);
			put(casing, i, 8, palette, 0.4);
			put(casing, 7, i, palette, 0.6);
			put(casing, 8, i, palette, 0.4);
		}
		return casing;
	}

	/** Wind mill: diagonal rotor blades. */
	private static BufferedImage rotor(BufferedImage casing, int[] palette) {
		for (int i = 2; i <= 13; i++) {
			put(casing, i, i, palette, 0.9);
			put(casing, i, 15 - i, palette, 0.7);
		}
		return casing;
	}

	/** Upright battery: cap on top, body with a highlight on the left and a red charge stripe. */
	static BufferedImage battery(int[] body, int[] cap) {
		BufferedImage image = blank();
		for (int y = 1; y <= 2; y++) {
			for (int x = 6; x <= 9; x++) {
				put(image, x, y, cap, 0.8 - (x - 6) * 0.1);
			}
		}
		for (int y = 3; y <= 14; y++) {
			for (int x = 4; x <= 11; x++) {
				double t = x == 4 ? 0.2 : x == 11 ? 0.15 : 0.7 - (x - 5) * 0.06;
				if (y == 3 || y == 14) {
					t = 0.25;
				}
				put(image, x, y, body, t);
			}
		}
		for (int y = 6; y <= 11; y++) {
			put(image, 7, y, RED_ALLOY, 0.7);
			put(image, 8, y, RED_ALLOY, 0.5);
		}
		return image;
	}

	/** Ore processing (ADR-0069): a heap of grit, clean grains, a pinch of dust. */
	private void oreSteps(List<Job> jobs, String id, int[] palette) {
		jobs.add(item("crushed_" + id + "_ore", () -> grit(recolor("item/gunpowder", palette), recolor("item/gunpowder", STONE_GRIT))));
		jobs.add(item("purified_" + id + "_ore", () -> recolor("item/sugar", palette)));
		jobs.add(item("tiny_" + id + "_dust", () -> tiny(recolor("item/glowstone_dust", palette))));
	}

	static final int[] STONE_GRIT = {0x3a3a3a, 0x5e5e5e, 0x7e7e7e, 0xa0a0a0};
	static final int[] WATER = {0x10234a, 0x1d4a8a, 0x3a78c8, 0x8ab8f0};

	/** Ore grit with grains of stone in it. */
	private static BufferedImage grit(BufferedImage ore, BufferedImage stone) {
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				if ((get(ore, x, y) >>> 24) != 0 && hash(x, y, 71) < 0.3) {
					for (int dy = 0; dy < scale; dy++) {
						for (int dx = 0; dx < scale; dx++) {
							ore.setRGB(x * scale + dx, y * scale + dy, stone.getRGB(x * scale + dx, y * scale + dy));
						}
					}
				}
			}
		}
		return ore;
	}

	/** Half size, low in the middle of the slot. */
	private static BufferedImage tiny(BufferedImage source) {
		BufferedImage image = blank();
		for (int y = 0; y < 8; y++) {
			for (int x = 0; x < 8; x++) {
				int pixel = get(source, x * 2, y * 2);
				if ((pixel >>> 24) == 0) {
					pixel = get(source, x * 2 + 1, y * 2 + 1);
				}
				set(image, x + 4, y + 6, pixel);
			}
		}
		return image;
	}

	private void metal(List<Job> jobs, String id, int[] palette, boolean ore, boolean ingotSet, boolean dust, boolean plate, boolean storage,
			boolean gear) {
		if (ore) {
			jobs.add(block(id + "_ore", () -> ore("block/stone", "block/iron_ore", palette)));
			jobs.add(block("deepslate_" + id + "_ore", () -> ore("block/deepslate", "block/deepslate_iron_ore", palette)));
			jobs.add(item("raw_" + id, () -> recolor("item/raw_iron", palette)));
			jobs.add(block("raw_" + id + "_block", () -> recolor("block/raw_iron_block", palette)));
			oreSteps(jobs, id, palette);
		}
		if (ingotSet) {
			jobs.add(item(id + "_ingot", () -> recolor("item/iron_ingot", palette)));
			jobs.add(item(id + "_nugget", () -> recolor("item/iron_nugget", palette)));
			if (storage) {
				jobs.add(block(id + "_block", () -> recolor("block/iron_block", palette)));
			}
		}
		if (dust) {
			jobs.add(item(id + "_dust", () -> recolor("item/glowstone_dust", palette)));
		}
		if (plate) {
			jobs.add(item(id + "_plate", () -> plate(palette)));
		}
		if (gear) {
			jobs.add(item(id + "_gear", () -> gear(palette)));
		}
	}

	private void gem(List<Job> jobs, String id, int[] palette, String shape) {
		jobs.add(item(id, () -> recolor(shape, palette)));
		jobs.add(block(id + "_block", () -> recolor("block/diamond_block", palette)));
		jobs.add(block(id + "_ore", () -> ore("block/stone", "block/diamond_ore", palette)));
		jobs.add(block("deepslate_" + id + "_ore", () -> ore("block/deepslate", "block/deepslate_diamond_ore", palette)));
	}

	private static Job block(String name, Painter painter) {
		return new Job(true, name, painter);
	}

	private static Job item(String name, Painter painter) {
		return new Job(false, name, painter);
	}

	@Override
	@SuppressWarnings("deprecation") // CachedOutput hashes with SHA-1 like vanilla providers
	public CompletableFuture<?> run(CachedOutput output) {
		return CompletableFuture.runAsync(() -> {
			for (Job job : jobs()) {
				BufferedImage image = job.painter().paint();
				PackOutput.PathProvider provider = job.block() ? blockPath : itemPath;
				Path path = provider.file(dev.hemicraft.HeMiCraft.id(job.name()), "png");
				try {
					ByteArrayOutputStream bytes = new ByteArrayOutputStream();
					ImageIO.write(image, "png", bytes);
					byte[] data = bytes.toByteArray();
					output.writeIfNeeded(path, data, Hashing.sha1().hashBytes(data));
					if (job.mcmeta() != null) {
						byte[] meta = job.mcmeta().getBytes(java.nio.charset.StandardCharsets.UTF_8);
						output.writeIfNeeded(path.resolveSibling(path.getFileName() + ".mcmeta"), meta, Hashing.sha1().hashBytes(meta));
					}
				} catch (IOException e) {
					throw new UncheckedIOException("Cannot write texture " + path, e);
				}
			}
			equipment(output);
		});
	}

	// ---------------------------------------------------------------- machines (Phase 5)

	static final int[] PCB = {0x0a2a10, 0x14501e, 0x2a8034, 0x5ab060};
	static final int[] ADVANCED_PCB = {0x2a0a3a, 0x501a6a, 0x8034a8, 0xb878e0};
	/** The blue overall of the village engineer. */
	static final int[] OVERALL = {0x14233c, 0x23426b, 0x3a659a, 0xd0a040};
	static final int[] RUST = {0x3a1e0e, 0x6a3a1a, 0x9a5a2a, 0xc88a52};
	static final int[] GLOW = {0x5a1000, 0xb03000, 0xf07010, 0xffd060};

	private void machines(List<Job> jobs) {
		jobs.add(block("machine_casing", () -> casingFrame(CASING)));
		jobs.add(block("advanced_machine_casing", () -> casingFrame(MFSU)));
		machineFront(jobs, "macerator", HCTextureProvider::teeth);
		machineFront(jobs, "extractor", HCTextureProvider::funnel);
		machineFront(jobs, "compressor", HCTextureProvider::press);
		machineFront(jobs, "recycler", HCTextureProvider::grate);
		machineFront(jobs, "refinery", HCTextureProvider::column);
		machineFront(jobs, "mass_fabricator", HCTextureProvider::matterOrb);
		machineFront(jobs, "canning_machine", HCTextureProvider::canPress);
		machineFront(jobs, "ore_washing_plant", HCTextureProvider::washer);
		// ADR-0069: whole-block cables, the charge pad, reinforced blocks
		for (boolean on : new boolean[]{false, true}) {
			String suffix = on ? "_on" : "";
			jobs.add(block("detector_cable" + suffix, () -> detectorCable(casing(), on)));
			jobs.add(block("splitter_cable" + suffix, () -> splitterCable(casing(), on)));
			jobs.add(block("charge_pad_top" + suffix, () -> chargePad(on)));
		}
		jobs.add(block("reinforced_stone", () -> reinforced(recolor("block/smooth_stone", CASING), false)));
		jobs.add(block("reinforced_glass", () -> reinforced(vanilla("block/glass"), true)));
		machineFront(jobs, "thermal_centrifuge", HCTextureProvider::rotor);
		jobs.add(block("electric_furnace_front", () -> recolorGreys("block/furnace_front", CASING)));
		jobs.add(block("electric_furnace_front_active", () -> recolorGreys("block/furnace_front_on", CASING)));
		jobs.add(block("induction_furnace_front", () -> coils(recolorGreys("block/furnace_front", MFSU), false)));
		jobs.add(block("induction_furnace_front_active", () -> coils(recolorGreys("block/furnace_front_on", MFSU), true)));

		jobs.add(item("electronic_circuit", () -> circuit(PCB, COPPER, COAL)));
		jobs.add(item("advanced_circuit", () -> circuit(ADVANCED_PCB, GOLD, LAPIS)));
		jobs.add(item("scrap", () -> recolor("item/flint", RUST)));
		jobs.add(item("tin_can", () -> tinCan(false)));
		jobs.add(item("filled_tin_can", () -> tinCan(true)));
		jobs.add(item("scrap_box", () -> crate(recolor("item/flint", RUST))));
		jobs.add(item("overclocker_upgrade", () -> upgrade(ELECTROTINE, HCTextureProvider::chevrons)));
		jobs.add(item("transformer_upgrade", () -> upgrade(COPPER, HCTextureProvider::coilSymbol)));
		jobs.add(item("energy_storage_upgrade", () -> upgrade(RED_ALLOY, HCTextureProvider::cellSymbol)));
		jobs.add(item("ejector_upgrade", () -> upgrade(GOLD, image -> arrow(image, true))));
		jobs.add(item("pulling_upgrade", () -> upgrade(PERIDOT, image -> arrow(image, false))));
	}

	/** Pattern drawn into the recessed window of a machine front. */
	@FunctionalInterface
	private interface FrontPattern {
		void draw(BufferedImage image, boolean active);
	}

	private void machineFront(List<Job> jobs, String id, FrontPattern pattern) {
		jobs.add(block(id + "_front", () -> window(casing(), pattern, false)));
		jobs.add(block(id + "_front_active", () -> window(casing(), pattern, true)));
	}

	/** Casing with a dark recessed window (3..12) and the machine's pattern inside. */
	private static BufferedImage window(BufferedImage casing, FrontPattern pattern, boolean active) {
		for (int y = 3; y <= 12; y++) {
			for (int x = 3; x <= 12; x++) {
				boolean shadow = x == 3 || y == 3;
				boolean light = x == 12 || y == 12;
				put(casing, x, y, CASING, shadow ? 0.0 : light ? 0.9 : 0.05);
			}
		}
		pattern.draw(casing, active);
		return casing;
	}

	/** A gold conductor across the block with a lamp in the middle, lit while energy passes. */
	private static BufferedImage detectorCable(BufferedImage image, boolean on) {
		for (int x = 0; x < 16; x++) {
			for (int y = 6; y <= 9; y++) {
				put(image, x, y, GOLD, y == 6 ? 0.85 : y == 9 ? 0.35 : 0.6);
			}
		}
		for (int y = 5; y <= 10; y++) {
			for (int x = 5; x <= 10; x++) {
				boolean rim = x == 5 || x == 10 || y == 5 || y == 10;
				put(image, x, y, rim ? IRON : RUBY, rim ? 0.45 : on ? 0.75 + (10 - x - y + 5) * 0.02 : 0.15);
			}
		}
		return image;
	}

	/** A gold conductor with a switch in the middle; with a signal the switch stands open. */
	private static BufferedImage splitterCable(BufferedImage image, boolean open) {
		for (int x = 0; x < 16; x++) {
			if (x >= 6 && x <= 9) {
				continue;
			}
			for (int y = 6; y <= 9; y++) {
				put(image, x, y, GOLD, y == 6 ? 0.85 : y == 9 ? 0.35 : 0.6);
			}
		}
		for (int i = 0; i < 5; i++) {
			int x = 6 + i;
			int y = open ? 9 - i : 7;
			put(image, Math.min(x, 9), y, open ? IRON : GOLD, 0.8);
			put(image, Math.min(x, 9), y + 1, open ? IRON : GOLD, 0.5);
		}
		put(image, 6, 10, COAL, 0.3);
		return image;
	}

	/** The top of a charge pad: a dark plate with a grid of contacts, blue while charging. */
	private BufferedImage chargePad(boolean on) {
		BufferedImage image = casing();
		for (int y = 2; y <= 13; y++) {
			for (int x = 2; x <= 13; x++) {
				boolean line = (x - 2) % 4 == 0 || (y - 2) % 4 == 0 || x == 13 || y == 13;
				put(image, x, y, line ? IRON : on ? SAPPHIRE : COAL, line ? 0.55 : on ? 0.55 + hash(x, y, 3) * 0.2 : 0.25);
			}
		}
		return image;
	}

	/** A steel mesh laid into the block: a frame and a cross. */
	private static BufferedImage reinforced(BufferedImage image, boolean glass) {
		for (int i = 0; i < 16; i++) {
			for (int[] at : new int[][]{{i, 0}, {i, 15}, {0, i}, {15, i}, {i, 7}, {7, i}}) {
				put(image, at[0], at[1], IRON, glass ? 0.5 : 0.35);
			}
		}
		if (!glass) {
			for (int i = 0; i < 16; i++) {
				put(image, i, 8, IRON, 0.15);
				put(image, 8, i, IRON, 0.15);
			}
		}
		return image;
	}

	/** Ore washing plant: a drum behind a window, water to its middle; churning when active. */
	private static void washer(BufferedImage image, boolean active) {
		for (int y = 4; y <= 11; y++) {
			for (int x = 4; x <= 11; x++) {
				double r = Math.hypot(x - 7.5, y - 7.5);
				if (r > 3.9) {
					continue;
				}
				boolean rim = r > 3.0;
				boolean water = y >= (active ? 7 + (x % 2) : 8);
				put(image, x, y, rim ? IRON : water ? WATER : CASING, rim ? 0.75 - (y - 4) * 0.04 : water ? 0.55 + hash(x, y, active ? 5 : 6) * 0.2 : 0.1);
			}
		}
	}

	/** Thermal centrifuge: a rotor in a glowing chamber when active. */
	private static void rotor(BufferedImage image, boolean active) {
		for (int y = 4; y <= 11; y++) {
			for (int x = 4; x <= 11; x++) {
				double r = Math.hypot(x - 7.5, y - 7.5);
				double angle = Math.atan2(y - 7.5, x - 7.5) + (active ? 0.4 : 0);
				boolean blade = r < 3.6 && Math.abs(Math.sin(angle * 2)) < 0.35;
				if (r < 1.2) {
					put(image, x, y, IRON, 0.9);
				} else if (blade) {
					put(image, x, y, IRON, 0.65 - r * 0.05);
				} else if (r < 3.9 && active) {
					put(image, x, y, GLOW, 0.35 + (3.9 - r) * 0.08);
				}
			}
		}
	}

	/** Macerator: two rows of interlocking grinder teeth. */
	private static void teeth(BufferedImage image, boolean active) {
		int[] palette = active ? GLOW : IRON;
		int shift = active ? 1 : 0;
		for (int x = 4; x <= 11; x++) {
			int h = (x + shift) % 3;
			for (int y = 4; y <= 5 + h; y++) {
				put(image, x, y, palette, 0.7 - (y - 4) * 0.1);
			}
			for (int y = 11 - ((x + 1 + shift) % 3); y <= 11; y++) {
				put(image, x, y, palette, 0.5 + (y - 9) * 0.1);
			}
		}
	}

	/** Extractor: a funnel narrowing towards a drop. */
	private static void funnel(BufferedImage image, boolean active) {
		for (int y = 4; y <= 8; y++) {
			for (int x = 4 + (y - 4); x <= 11 - (y - 4); x++) {
				put(image, x, y, IRON, 0.8 - (y - 4) * 0.1);
			}
		}
		int[] drop = active ? RESIN : IRON;
		put(image, 7, 9, IRON, 0.4);
		put(image, 8, 9, IRON, 0.4);
		for (int y = 10; y <= 11; y++) {
			put(image, 7, y, drop, active ? 0.8 : 0.3);
			put(image, 8, y, drop, active ? 0.6 : 0.2);
		}
	}

	/** Compressor: two press plates that close while working. */
	private static void press(BufferedImage image, boolean active) {
		int gap = active ? 1 : 3;
		int top = 7 - gap;
		int bottom = 8 + gap;
		for (int x = 4; x <= 11; x++) {
			for (int y = 4; y <= top; y++) {
				put(image, x, y, IRON, y == top ? 0.95 : 0.6);
			}
			for (int y = bottom; y <= 11; y++) {
				put(image, x, y, IRON, y == bottom ? 0.95 : 0.5);
			}
		}
		if (active) {
			for (int x = 5; x <= 10; x++) {
				put(image, x, 7, COAL, 0.8);
				put(image, x, 8, COAL, 0.6);
			}
		}
	}

	/** Refinery: a distilling column with fuel rising in it while working. */
	private static void column(BufferedImage image, boolean active) {
		for (int y = 4; y <= 11; y++) {
			for (int x = 6; x <= 9; x++) {
				boolean wall = x == 6 || x == 9;
				if (wall) {
					put(image, x, y, IRON, x == 6 ? 0.85 : 0.55);
				} else {
					put(image, x, y, active && y >= 7 ? FUEL : OIL, active ? 0.5 + (11 - y) * 0.05 : 0.4);
				}
			}
		}
		for (int x = 5; x <= 10; x++) {
			put(image, x, 4, IRON, 0.95);
			put(image, x, 11, IRON, 0.35);
		}
	}

	/** Recycler: a shredder grate; glowing slots while working. */
	private static void grate(BufferedImage image, boolean active) {
		for (int y = 4; y <= 11; y++) {
			for (int x = 4; x <= 11; x++) {
				if (x % 2 == 0) {
					put(image, x, y, IRON, 0.75 - (y - 4) * 0.04);
				} else if (active) {
					put(image, x, y, GLOW, 0.3 + ((x + y) % 3) * 0.15);
				}
			}
		}
	}

	/** Canning machine: a tin can under a press head; the can carries a label while working. */
	private static void canPress(BufferedImage image, boolean active) {
		for (int x = 5; x <= 10; x++) {
			put(image, x, 4, IRON, 0.9);
			put(image, x, 5, IRON, 0.55);
		}
		put(image, 7, 6, IRON, 0.7);
		put(image, 8, 6, IRON, 0.5);
		for (int y = 7; y <= 11; y++) {
			for (int x = 5; x <= 10; x++) {
				boolean label = active && y >= 8 && y <= 10;
				put(image, x, y, label ? RUBY : TIN, label ? 0.45 + (x - 5) * 0.05 : 0.85 - (x - 5) * 0.1);
			}
		}
	}

	/** Tin can: a short cylinder with rims; the filled can has a red label. */
	static BufferedImage tinCan(boolean filled) {
		BufferedImage image = blank();
		for (int y = 4; y <= 13; y++) {
			for (int x = 4; x <= 11; x++) {
				boolean rim = y == 4 || y == 13;
				boolean label = filled && y >= 6 && y <= 11;
				double t = 0.9 - (x - 4) * 0.08;
				put(image, x, y, label ? RUBY : TIN, rim ? t - 0.2 : label ? t - 0.2 : t);
			}
		}
		for (int x = 5; x <= 10; x++) {
			put(image, x, 3, TIN, 0.95);
		}
		if (filled) {
			for (int x = 6; x <= 9; x++) {
				put(image, x, 8, MARBLE, 0.9);
				put(image, x, 9, MARBLE, 0.7);
			}
		}
		return image;
	}

	/** Induction furnace: copper coil stripes on both sides of the furnace front. */
	private static BufferedImage coils(BufferedImage front, boolean active) {
		for (int y = 1; y <= 14; y += 2) {
			for (int x : new int[] {1, 2, 13, 14}) {
				put(front, x, y, active ? GLOW : COPPER, active ? 0.75 : 0.65);
			}
		}
		return front;
	}

	private BufferedImage casingFrame(int[] palette) {
		BufferedImage image = bordered(recolor("block/iron_block", palette), palette, 0.95);
		for (int i = 1; i <= 14; i++) {
			put(image, i, 1, palette, 0.15);
			put(image, 1, i, palette, 0.15);
		}
		for (int i = 3; i <= 12; i++) {
			put(image, i, i, palette, 0.25);
			put(image, i, 15 - i, palette, 0.25);
		}
		return image;
	}

	/** Circuit board: bevelled board, metal traces and a dark chip in the middle. */
	private static BufferedImage circuit(int[] board, int[] traces, int[] chip) {
		BufferedImage image = plate(board);
		for (int i = 3; i <= 12; i++) {
			put(image, i, 4, traces, 0.7);
			put(image, i, 11, traces, 0.7);
			put(image, 4, i, traces, 0.6);
			put(image, 11, i, traces, 0.6);
		}
		for (int y = 6; y <= 9; y++) {
			for (int x = 6; x <= 9; x++) {
				put(image, x, y, chip, x == 6 || y == 6 ? 0.8 : 0.3);
			}
		}
		return image;
	}

	/** Wooden crate with the scrap peeking out of the top. */
	private BufferedImage crate(BufferedImage scrap) {
		BufferedImage image = blank();
		for (int y = 4; y <= 6; y++) {
			for (int x = 3; x <= 12; x++) {
				blit(image, x, y, scrap, x, y + 2, 0);
			}
		}
		for (int y = 7; y <= 14; y++) {
			for (int x = 2; x <= 13; x++) {
				boolean frame = x == 2 || x == 13 || y == 7 || y == 14;
				boolean plank = y == 10 || y == 11;
				put(image, x, y, WOOD, frame ? 0.2 : plank ? 0.55 : 0.75 - ((x * 3 + y) % 4) * 0.05);
			}
		}
		return image;
	}

	/** Upgrade module: a casing-coloured plate with a coloured symbol. */
	private static BufferedImage upgrade(int[] symbolPalette, java.util.function.Consumer<SymbolCanvas> symbol) {
		BufferedImage image = plate(CASING);
		symbol.accept(new SymbolCanvas(image, symbolPalette));
		return image;
	}

	/** Image plus the palette of the symbol to draw. */
	private record SymbolCanvas(BufferedImage image, int[] palette) {
		void dot(int x, int y, double t) {
			put(image, x, y, palette, t);
		}
	}

	private static void chevrons(SymbolCanvas c) {
		for (int row = 0; row < 2; row++) {
			int top = 4 + row * 4;
			for (int i = 0; i < 4; i++) {
				c.dot(4 + i, top + i, 0.85);
				c.dot(11 - i, top + i, 0.85);
				c.dot(4 + i, top + i + 1, 0.45);
				c.dot(11 - i, top + i + 1, 0.45);
			}
		}
	}

	private static void coilSymbol(SymbolCanvas c) {
		for (int y = 4; y <= 11; y++) {
			for (int x = 5; x <= 10; x++) {
				if (y % 2 == 0) {
					c.dot(x, y, 0.85 - (x - 5) * 0.08);
				}
			}
		}
		for (int y = 4; y <= 11; y++) {
			c.dot(7, y, 0.3);
			c.dot(8, y, 0.3);
		}
	}

	private static void cellSymbol(SymbolCanvas c) {
		for (int y = 5; y <= 11; y++) {
			for (int x = 6; x <= 9; x++) {
				c.dot(x, y, y <= 6 ? 0.3 : 0.75 - (x - 6) * 0.1);
			}
		}
		c.dot(7, 4, 0.6);
		c.dot(8, 4, 0.6);
	}

	/** Arrow pointing out of the module (ejector) or into it (pulling). */
	private static void arrow(SymbolCanvas c, boolean out) {
		for (int x = 4; x <= 11; x++) {
			c.dot(x, 7, 0.85);
			c.dot(x, 8, 0.55);
		}
		int tip = out ? 11 : 4;
		int dir = out ? -1 : 1;
		for (int i = 1; i <= 3; i++) {
			c.dot(tip + dir * i, 7 - i, 0.8);
			c.dot(tip + dir * i, 8 + i, 0.5);
		}
	}

	// ---------------------------------------------------------------- logistics (Phase 6)

	static final int[] VOID_PIPE = {0x05020a, 0x140a24, 0x2a1648, 0x4a2a78};
	static final int[] EMERALD = {0x0a4a1e, 0x179a44, 0x41d07a, 0xb0ffd0};

	private void logistics(List<Job> jobs) {
		// metal tubes in the colours of their IC2 materials (ADR-0065)
		Map<String, int[]> pipes = new java.util.LinkedHashMap<>();
		pipes.put("wooden", COPPER);
		pipes.put("cobblestone", TIN);
		pipes.put("stone", BRONZE);
		pipes.put("sandstone", RUBBER);
		pipes.put("iron", REFINED_IRON);
		pipes.put("gold", GOLD);
		pipes.put("diamond", DIAMOND);
		pipes.put("emerald", EMERALD);
		pipes.put("obsidian", OBSIDIAN);
		pipes.put("void", VOID_PIPE);
		pipes.put("clay", LEAD);
		java.util.Set<String> fluids = java.util.Set.of("wooden", "cobblestone", "stone", "sandstone", "iron", "gold", "diamond", "void");
		pipes.forEach((name, palette) -> {
			jobs.add(block(name + "_pipe", () -> pipe(recolor("block/iron_block", palette))));
			if (fluids.contains(name)) {
				jobs.add(block(name + "_fluid_pipe", () -> fluidPipe(pipe(recolor("block/iron_block", palette)))));
			}
		});
		jobs.add(block("bulk_crate_side", () -> bulkCrate(false)));
		jobs.add(block("bulk_crate_front", () -> bulkCrate(true)));
		jobs.add(block("tank", this::tank));
		jobs.add(block("pump_side", () -> pumpSide(casing())));
		jobs.add(block("flood_gate_side", () -> floodGateSide(casing())));
		fluid(jobs, "oil", OIL);
		fluid(jobs, "fuel", FUEL);
		jobs.add(block("redstone_engine_side", () -> engineSide(vanilla("block/oak_planks"), RED_ALLOY)));
		jobs.add(block("combustion_engine_side", () -> semifluidSide(casing())));
		int[][] stages = {SAPPHIRE, PERIDOT, GOLD, RUBY};
		for (int stage = 0; stage < stages.length; stage++) {
			int[] palette = stages[stage];
			jobs.add(block("engine_front_" + stage, () -> engineFront(casing(), palette)));
		}
		machineFront(jobs, "quarry", HCTextureProvider::drillBit);
		machineFront(jobs, "mining_well", HCTextureProvider::wellShaft);
		for (boolean active : new boolean[] {false, true}) {
			jobs.add(block("industrial_plant_front" + (active ? "_active" : ""), () -> {
				BufferedImage front = recolor("block/iron_block", MFSU);
				window(front, HCTextureProvider::gear, active);
				return bordered(front, GOLD, 0.5);
			}));
		}
		jobs.add(block("plant_port", () -> portHole(casingFrame(MFSU))));
		machineFront(jobs, "filler", HCTextureProvider::fillerGrid);
		machineFront(jobs, "farming_machine", HCTextureProvider::wheat);
		machineFront(jobs, "auto_crafter", HCTextureProvider::craftingGrid);
		jobs.add(block("frame", HCTextureProvider::frame));
		jobs.add(block("mining_pipe", () -> miningPipe(vanilla("block/iron_block"))));
		jobs.add(block("landmark", this::landmark));
	}

	/** Quarry: a diamond drill head pointing down, spinning (lighter) while working. */
	private static void drillBit(BufferedImage image, boolean active) {
		for (int y = 4; y <= 11; y++) {
			int half = Math.max(0, (11 - y) / 2);
			for (int x = 8 - half - 1; x <= 7 + half + 1; x++) {
				boolean edge = x == 8 - half - 1 || x == 7 + half + 1;
				put(image, x, y, edge ? IRON : DIAMOND, edge ? 0.5 : (active ? 0.55 + ((x + y) % 2) * 0.3 : 0.45));
			}
		}
	}

	/** Auto crafter: a 3×3 crafting grid whose cells light up while it works. */
	private static void craftingGrid(BufferedImage image, boolean active) {
		for (int y = 4; y <= 11; y++) {
			for (int x = 4; x <= 11; x++) {
				boolean line = (x - 4) % 3 == 2 || (y - 4) % 3 == 2;
				if (line) {
					put(image, x, y, WOOD_GRID, 0.35);
				} else {
					put(image, x, y, active ? GOLD : WOOD_GRID, active ? 0.4 + ((x + y) % 3) * 0.15 : 0.7);
				}
			}
		}
	}

	static final int[] WOOD_GRID = {0x3a2a14, 0x6a4c28, 0x9a7444, 0xc8a070};

	/** Farming machine: three ears on a field, green until it works. */
	private static void wheat(BufferedImage image, boolean active) {
		int ear = active ? 0xFFE8C040 : 0xFF6FA83A;
		int light = active ? 0xFFFFE890 : 0xFFA0D860;
		for (int x = 4; x <= 11; x++) {
			set(image, x, 11, 0xFF5A3A20);
			set(image, x, 10, x % 2 == 0 ? 0xFF6E4A2A : 0xFF5A3A20);
		}
		for (int x = 5; x <= 10; x += 2) {
			int top = x == 7 ? 4 : 5;
			for (int y = top; y <= 9; y++) {
				set(image, x, y, y < top + 3 ? (y - top) % 2 == 0 ? light : ear : 0xFF4C7A28);
			}
		}
	}

	private static final String[] GEAR = {
		".X.XX.X.",
		"XXXXXXXX",
		".XXXXXX.",
		"XXX..XXX",
		"XXX..XXX",
		".XXXXXX.",
		"XXXXXXXX",
		".X.XX.X."};

	/** Plant: a large gear, glowing while it works. */
	private static void gear(BufferedImage image, boolean active) {
		for (int y = 0; y < GEAR.length; y++) {
			for (int x = 0; x < GEAR.length; x++) {
				if (GEAR[y].charAt(x) == 'X') {
					put(image, x + 4, y + 4, active ? GLOW : GOLD, 0.85 - 0.035 * (x + y));
				}
			}
		}
	}

	/** A dark opening with a golden rim. */
	private static BufferedImage portHole(BufferedImage image) {
		for (int y = 4; y <= 11; y++) {
			for (int x = 4; x <= 11; x++) {
				boolean rim = x == 4 || x == 11 || y == 4 || y == 11;
				put(image, x, y, rim ? GOLD : COAL, rim ? (x == 4 || y == 4 ? 0.75 : 0.45) : 0.05 + (y - 4) * 0.03);
			}
		}
		return image;
	}

	/** Filler front: a 3 x 3 grid of brick cells, lit up while it works. */
	private static void fillerGrid(BufferedImage image, boolean active) {
		for (int y = 4; y <= 11; y++) {
			for (int x = 4; x <= 11; x++) {
				boolean seam = (x - 4) % 3 == 2 || (y - 4) % 3 == 2;
				put(image, x, y, seam ? COAL : active ? GLOW : LAPIS, seam ? 0.2 : 0.55 + (11 - y) * 0.04);
			}
		}
	}

	/** Mining well: a pipe going down into a dark shaft with a drill tip. */
	private static void wellShaft(BufferedImage image, boolean active) {
		for (int y = 4; y <= 11; y++) {
			for (int x = 4; x <= 11; x++) {
				put(image, x, y, COAL, 0.1 + (11 - y) * 0.02);
			}
			for (int x = 7; x <= 8; x++) {
				put(image, x, y, IRON, x == 7 ? 0.8 : 0.5);
			}
		}
		put(image, 7, 11, active ? GLOW : IRON, 0.7);
		put(image, 8, 11, active ? GLOW : IRON, 0.5);
	}

	/** Quarry frame: an iron skeleton with hazard-yellow corners; see-through (cut-out). */
	private static BufferedImage frame() {
		BufferedImage out = blank();
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				boolean bar = x <= 2 || x >= 13 || y <= 2 || y >= 13;
				if (!bar) {
					continue;
				}
				boolean corner = (x <= 2 || x >= 13) && (y <= 2 || y >= 13);
				boolean outer = x == 0 || y == 0 || x == 15 || y == 15;
				put(out, x, y, corner ? GOLD : IRON, outer ? 0.3 : corner ? 0.8 : 0.6 + ((x + y) % 2) * 0.1);
			}
		}
		return out;
	}

	/** Mining pipe: iron with dark seams every four pixels (the model uses u 5..11). */
	private static BufferedImage miningPipe(BufferedImage iron) {
		BufferedImage out = copy(iron);
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				if (x == 5 || x == 10 || y % 4 == 0) {
					shadeCell(out, x, y, x == 10 ? 0.5 : 0.7);
				}
			}
		}
		return out;
	}

	/** Landmark: the redstone torch with a lapis head. */
	private BufferedImage landmark() {
		BufferedImage torch = vanilla("block/redstone_torch");
		boolean[][] mask = new boolean[torch.getWidth()][torch.getHeight()];
		for (int y = 0; y < torch.getHeight(); y++) {
			for (int x = 0; x < torch.getWidth(); x++) {
				int argb = torch.getRGB(x, y);
				mask[x][y] = (argb >>> 24) > 0 && saturation(argb) > 60 && ((argb >> 16) & 0xFF) > ((argb >> 8) & 0xFF) + 40;
			}
		}
		return recolor(torch, LAPIS, mask);
	}

	static final int[] OIL = {0x050403, 0x16110c, 0x2c2218, 0x4a3a28};
	static final int[] FUEL = {0x6a5200, 0xb08c10, 0xe8c030, 0xfff0a0};

	/** Fluid: the animated vanilla water strips recoloured, plus a bucket with the fluid in it. */
	private void fluid(List<Job> jobs, String id, int[] palette) {
		jobs.add(new Job(true, id + "_still", () -> recolorStrip("block/water_still", palette), "{\"animation\":{\"frametime\":2}}"));
		jobs.add(new Job(true, id + "_flow", () -> recolorStrip("block/water_flow", palette), "{\"animation\":{}}"));
		jobs.add(item(id + "_bucket", () -> bucket(palette)));
	}

	/** Recolours a whole animation strip (all frames). */
	private BufferedImage recolorStrip(String vanillaPath, int[] palette) {
		BufferedImage source = java.util.Objects.requireNonNull(this.source.apply(vanillaPath), vanillaPath);
		boolean[][] mask = new boolean[source.getWidth()][source.getHeight()];
		for (int y = 0; y < source.getHeight(); y++) {
			for (int x = 0; x < source.getWidth(); x++) {
				mask[x][y] = (source.getRGB(x, y) >>> 24) > 0;
			}
		}
		BufferedImage out = recolor(source, palette, mask);
		for (int y = 0; y < out.getHeight(); y++) {
			for (int x = 0; x < out.getWidth(); x++) {
				out.setRGB(x, y, out.getRGB(x, y) | 0xff000000); // opaque: oil and fuel are not see-through
			}
		}
		return out;
	}

	/** Bucket: the vanilla water bucket with its water pixels recoloured. */
	private BufferedImage bucket(int[] palette) {
		BufferedImage empty = vanilla("item/bucket");
		BufferedImage full = copy(vanilla("item/water_bucket"));
		boolean[][] mask = new boolean[full.getWidth()][full.getHeight()];
		for (int y = 0; y < full.getHeight(); y++) {
			for (int x = 0; x < full.getWidth(); x++) {
				mask[x][y] = (full.getRGB(x, y) >>> 24) > 0 && full.getRGB(x, y) != empty.getRGB(x, y);
			}
		}
		return recolor(full, palette, mask);
	}

	/** Engine side: the body material with a frame and a piston band across the middle. */
	private static BufferedImage engineSide(BufferedImage material, int[] accent) {
		BufferedImage image = bordered(copy(material), COAL, 0.6);
		for (int x = 1; x <= 14; x++) {
			put(image, x, 6, accent, 0.9);
			put(image, x, 7, accent, 0.6);
			put(image, x, 8, accent, 0.5);
			put(image, x, 9, accent, 0.25);
		}
		return image;
	}

	/** Semifluid generator side: an IC2 casing with a fuel gauge window. */
	private static BufferedImage semifluidSide(BufferedImage casing) {
		for (int y = 3; y <= 12; y++) {
			for (int x = 5; x <= 10; x++) {
				boolean frame = x == 5 || x == 10 || y == 3 || y == 12;
				if (frame) {
					put(casing, x, y, COAL, x == 5 || y == 3 ? 0.3 : 0.55);
				} else {
					put(casing, x, y, y < 7 ? GLASS_FIBRE : FUEL, y < 7 ? 0.25 : (x == 6 ? 0.9 : 0.6));
				}
			}
		}
		return casing;
	}

	/** Engine front: an output socket ringed by a heat light (blue, green, yellow, red). */
	private static BufferedImage engineFront(BufferedImage casing, int[] light) {
		for (int y = 3; y <= 12; y++) {
			for (int x = 3; x <= 12; x++) {
				boolean ring = x <= 4 || x >= 11 || y <= 4 || y >= 11;
				boolean inner = x >= 6 && x <= 9 && y >= 6 && y <= 9;
				if (ring) {
					put(casing, x, y, light, x == 3 || y == 3 ? 0.9 : 0.6);
				} else if (inner) {
					put(casing, x, y, COAL, 0.2);
				} else {
					put(casing, x, y, IRON, 0.7);
				}
			}
		}
		return casing;
	}

	/** Fluid pipes: the item pipe texture with a blue band on the rim, so the two kinds are told apart at a glance. */
	private static BufferedImage fluidPipe(BufferedImage pipe) {
		for (int i = 0; i < 16; i++) {
			for (int edge : new int[] {4, 11}) {
				if (((get(pipe, i, edge) >>> 24) != 0) && (i < 4 || i > 11 || i % 2 == 0)) {
					put(pipe, i, edge, SAPPHIRE, 0.55);
				}
				if (((get(pipe, edge, i) >>> 24) != 0) && (i < 4 || i > 11 || i % 2 == 0)) {
					put(pipe, edge, i, SAPPHIRE, 0.55);
				}
			}
		}
		return pipe;
	}

	/** Planks in a steel frame; the front has a dark board for the item and its count. */
	private BufferedImage bulkCrate(boolean front) {
		BufferedImage image = copy(vanilla("block/spruce_planks"));
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				int edge = Math.min(Math.min(x, 15 - x), Math.min(y, 15 - y));
				boolean corner = Math.min(x, 15 - x) < 3 && Math.min(y, 15 - y) < 3;
				if (edge == 0 || corner) {
					double light = x + y < 15 ? 0.72 : 0.42;
					put(image, x, y, CASING, corner && edge == 1 && Math.min(x, 15 - x) == Math.min(y, 15 - y) ? 0.95 : light);
				} else if (front && edge >= 3) {
					put(image, x, y, CASING, edge == 3 ? (x + y < 15 ? 0.05 : 0.3) : 0.12);
				}
			}
		}
		return image;
	}

	private BufferedImage tank() {
		BufferedImage glass = vanilla("block/glass");
		BufferedImage out = blank();
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				boolean frame = x <= 1 || x >= 14 || y <= 1 || y >= 14;
				if (frame) {
					put(out, x, y, IRON, x == 0 || y == 0 || x == 15 || y == 15 ? 0.25 : 0.55);
				} else {
					blit(out, x, y, glass, x, y, 128);
				}
			}
		}
		return out;
	}

	/** Pump: casing with a vertical intake pipe and a blue gauge. */
	private static BufferedImage pumpSide(BufferedImage casing) {
		for (int y = 2; y <= 15; y++) {
			for (int x = 6; x <= 9; x++) {
				put(casing, x, y, IRON, x == 6 ? 0.3 : x == 9 ? 0.5 : 0.75);
			}
		}
		for (int y = 3; y <= 6; y++) {
			for (int x = 2; x <= 4; x++) {
				put(casing, x, y, SAPPHIRE, y == 3 ? 0.9 : 0.5);
			}
		}
		return casing;
	}

	/** Flood gate: casing with a grate of horizontal slots showing water. */
	private static BufferedImage floodGateSide(BufferedImage casing) {
		for (int y = 3; y <= 12; y += 3) {
			for (int x = 3; x <= 12; x++) {
				put(casing, x, y, IRON, 0.2);
				put(casing, x, y + 1, SAPPHIRE, 0.6);
			}
		}
		return casing;
	}

	/**
	 * Pipe texture for the 8-pixel pipe models (core faces use u/v 4..12, arms 0..4 and 12..16): the material with a
	 * darker rim and see-through windows, so travelling items are visible. The windows make the block cut-out.
	 */
	private static BufferedImage pipe(BufferedImage material) {
		BufferedImage out = copy(material);
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				boolean core = x >= 4 && x <= 11 && y >= 4 && y <= 11;
				boolean window = (core && x >= 6 && x <= 9 && y >= 6 && y <= 9)
					|| (!core && y >= 6 && y <= 9 && (x < 3 || x > 12))
					|| (!core && x >= 6 && x <= 9 && (y < 3 || y > 12));
				if (window) {
					set(out, x, y, 0);
				} else if (x == 4 || x == 11 || y == 4 || y == 11) {
					shadeCell(out, x, y, 0.6);
				}
			}
		}
		return out;
	}

	private static int shade(int argb, double factor) {
		int r = (int) (((argb >> 16) & 0xFF) * factor);
		int g = (int) (((argb >> 8) & 0xFF) * factor);
		int b = (int) ((argb & 0xFF) * factor);
		return 0xFF000000 | (r << 16) | (g << 8) | b;
	}

	// ---------------------------------------------------------------- painting helpers

	private synchronized BufferedImage vanilla(String path) {
		return vanillaCache.computeIfAbsent(path, p -> {
			BufferedImage read = source.apply(p);
			if (read == null) {
				throw new IllegalStateException("Vanilla texture not found: " + p);
			}
			// animated textures are vertical strips: keep the first frame
			return resize(copy(read, Math.min(read.getHeight(), read.getWidth())), 16 * scale);
		});
	}

	/** Nearest-neighbour resize of a square image, so textures from packs of other resolutions mix. */
	private static BufferedImage resize(BufferedImage image, int size) {
		if (image.getWidth() == size && image.getHeight() == size) {
			return image;
		}
		BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				out.setRGB(x, y, image.getRGB(x * image.getWidth() / size, y * image.getHeight() / size));
			}
		}
		return out;
	}

	/** A square copy (the first frame of a strip). */
	private static BufferedImage copy(BufferedImage source) {
		return copy(source, source.getWidth());
	}

	private static BufferedImage copy(BufferedImage source, int height) {
		BufferedImage out = new BufferedImage(source.getWidth(), height, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < source.getWidth(); x++) {
				out.setRGB(x, y, source.getRGB(x, y));
			}
		}
		return out;
	}

	static double luminance(int argb) {
		int r = (argb >> 16) & 0xFF;
		int g = (argb >> 8) & 0xFF;
		int b = argb & 0xFF;
		return (0.299 * r + 0.587 * g + 0.114 * b) / 255.0;
	}

	/** Piecewise-linear lookup in a 4-stop palette, t in [0, 1]. */
	static int paletteColor(int[] palette, double t) {
		double clamped = Math.max(0, Math.min(1, t));
		double scaled = clamped * (palette.length - 1);
		int index = Math.min((int) scaled, palette.length - 2);
		double f = scaled - index;
		int a = palette[index];
		int b = palette[index + 1];
		int r = (int) Math.round(((a >> 16) & 0xFF) * (1 - f) + ((b >> 16) & 0xFF) * f);
		int g = (int) Math.round(((a >> 8) & 0xFF) * (1 - f) + ((b >> 8) & 0xFF) * f);
		int bl = (int) Math.round((a & 0xFF) * (1 - f) + (b & 0xFF) * f);
		return (r << 16) | (g << 8) | bl;
	}

	/** Recolours every opaque pixel of {@code source} by its luminance, normalised over the given mask. */
	private static BufferedImage recolor(BufferedImage source, int[] palette, boolean[][] mask) {
		double min = 1;
		double max = 0;
		for (int y = 0; y < source.getHeight(); y++) {
			for (int x = 0; x < source.getWidth(); x++) {
				if (mask[x][y]) {
					double l = luminance(source.getRGB(x, y));
					min = Math.min(min, l);
					max = Math.max(max, l);
				}
			}
		}
		double range = Math.max(max - min, 1e-6);
		BufferedImage out = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < source.getHeight(); y++) {
			for (int x = 0; x < source.getWidth(); x++) {
				int argb = source.getRGB(x, y);
				if (mask[x][y]) {
					int alpha = argb >>> 24;
					out.setRGB(x, y, (alpha << 24) | paletteColor(palette, (luminance(argb) - min) / range));
				} else {
					out.setRGB(x, y, argb);
				}
			}
		}
		return out;
	}

	private BufferedImage recolor(String vanillaPath, int[] palette) {
		BufferedImage source = vanilla(vanillaPath);
		boolean[][] mask = new boolean[source.getWidth()][source.getHeight()];
		for (int y = 0; y < source.getHeight(); y++) {
			for (int x = 0; x < source.getWidth(); x++) {
				mask[x][y] = (source.getRGB(x, y) >>> 24) > 0;
			}
		}
		return recolor(source, palette, mask);
	}

	/** Ore: the base stone with the spots of a vanilla ore (pixels differing from its base) recoloured. */
	private BufferedImage ore(String basePath, String donorOrePath, int[] palette) {
		return ore(vanilla(basePath), donorOrePath, palette);
	}

	/** The same on a base of our own; a null palette keeps the colours of the donor's spots. */
	private BufferedImage ore(BufferedImage base, String donorOrePath, int @org.jspecify.annotations.Nullable [] palette) {
		BufferedImage donor = vanilla(donorOrePath);
		boolean[][] mask = new boolean[donor.getWidth()][donor.getHeight()];
		for (int y = 0; y < donor.getHeight(); y++) {
			for (int x = 0; x < donor.getWidth(); x++) {
				// ore spots are coloured, the stone around them is grey (the donor's stone is not always identical to the base)
				int argb = donor.getRGB(x, y);
				mask[x][y] = saturation(argb) > 24 && colorDistance(argb, base.getRGB(x, y)) > 30;
			}
		}
		BufferedImage spots = palette == null ? donor : recolor(donor, palette, mask);
		BufferedImage out = copy(base, base.getHeight());
		for (int y = 0; y < out.getHeight(); y++) {
			for (int x = 0; x < out.getWidth(); x++) {
				if (mask[x][y]) {
					out.setRGB(x, y, spots.getRGB(x, y));
				}
			}
		}
		return out;
	}

	private static int saturation(int argb) {
		int r = (argb >> 16) & 0xFF;
		int g = (argb >> 8) & 0xFF;
		int b = argb & 0xFF;
		return Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b));
	}

	private static int colorDistance(int a, int b) {
		return Math.abs(((a >> 16) & 0xFF) - ((b >> 16) & 0xFF)) + Math.abs(((a >> 8) & 0xFF) - ((b >> 8) & 0xFF))
			+ Math.abs((a & 0xFF) - (b & 0xFF));
	}

	/**
	 * Bark of the Para rubber tree: smooth and grey-brown, with pale lichen patches and small horizontal lenticels.
	 */
	private BufferedImage rubberBark() {
		BufferedImage out = recolor("block/pale_oak_log", RUBBER_BARK);
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				double patch = noise(x, y, 4, 31);
				if (patch > 0.66) {
					put(out, x, y, LICHEN, 0.35 + (patch - 0.66) * 1.6);
				} else if (hash(x, y, 57) > 0.93 && x < 15) {
					put(out, x, y, RUBBER_BARK, 0.05);
					put(out, x + 1, y, RUBBER_BARK, 0.1);
				}
			}
		}
		return out;
	}

	/**
	 * Leaves of the Para rubber tree: long, glossy leaflets in threes with a pale midrib, and gaps between the
	 * clusters. Drawn with wrap-around so the texture tiles.
	 */
	private static BufferedImage rubberLeaves() {
		BufferedImage image = blank();
		double[][] shade = new double[16][16];
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				shade[y][x] = hash(x, y, 11) < 0.3 ? -1 : 0.08 + hash(x, y, 12) * 0.08;
			}
		}
		double[][] clusters = {{3, 3, 0.4}, {11, 4, 2.3}, {6, 10, 4.1}, {13, 12, 5.3}, {1, 13, 1.3}, {8, 1, 3.3}};
		for (double[] cluster : clusters) {
			for (int k = -1; k <= 1; k++) {
				double angle = cluster[2] + k * 0.75;
				double dx = Math.cos(angle);
				double dy = Math.sin(angle);
				double cx = cluster[0] + dx * 3.0;
				double cy = cluster[1] + dy * 3.0;
				for (int y = -5; y <= 5; y++) {
					for (int x = -5; x <= 5; x++) {
						double px = Math.floor(cx) + x + 0.5 - cx;
						double py = Math.floor(cy) + y + 0.5 - cy;
						double along = px * dx + py * dy;
						double across = -px * dy + py * dx;
						double r = along * along / (3.1 * 3.1) + across * across / (1.25 * 1.25);
						if (r > 1) {
							continue;
						}
						int gx = Math.floorMod((int) Math.floor(cx) + x, 16);
						int gy = Math.floorMod((int) Math.floor(cy) + y, 16);
						double t = Math.abs(across) < 0.4 ? 0.8 : across < 0 ? 0.62 : 0.4;
						shade[gy][gx] = r > 0.75 ? Math.min(t, 0.3) : t;
					}
				}
			}
		}
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				if (shade[y][x] >= 0) {
					put(image, x, y, RUBBER_LEAVES_GREY, shade[y][x]);
				}
			}
		}
		return image;
	}

	/** Growth rings of rubber wood inside a ring of bark. */
	private BufferedImage rubberLogTop() {
		BufferedImage out = recolor("block/cherry_log_top", RUBBER_WOOD);
		BufferedImage bark = rubberBark();
		int size = out.getWidth();
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				if (Math.min(Math.min(x, y), Math.min(size - 1 - x, size - 1 - y)) < scale) {
					out.setRGB(x, y, bark.getRGB(x, y));
				}
			}
		}
		return out;
	}

	/**
	 * Rubber log side with a short slanted tapping cut: pale wood with a shadow under it. Fresh resin runs from its lower
	 * end in a thin thread and hangs in a round drop with a glint; a tapped cut only has dark, dried resin in it.
	 */
	private BufferedImage tappedLog(int[] resin, boolean wet) {
		BufferedImage out = rubberBark();
		for (int i = 0; i < 5; i++) {
			int x = 5 + i;
			int y = 6 + i / 2;
			put(out, x, y, RUBBER_WOOD, 0.85);
			put(out, x, y + 1, resin, wet ? 0.45 : 0.2);
		}
		if (!wet) {
			put(out, 9, 9, resin, 0.3);
			return out;
		}
		put(out, 9, 9, resin, 0.7);
		put(out, 9, 10, resin, 0.6);
		// the drop: two by two, lit from the top left, a little shadow on the bark under it
		put(out, 9, 11, resin, 1.0);
		put(out, 10, 11, resin, 0.7);
		put(out, 9, 12, resin, 0.75);
		put(out, 10, 12, resin, 0.5);
		put(out, 9, 13, RUBBER_BARK, 0.15);
		return out;
	}

	/** A young broad-leaved tree: the vanilla jungle sapling with a grey stem and fresh green leaves. */
	private BufferedImage rubberSapling() {
		BufferedImage source = vanilla("block/jungle_sapling");
		boolean[][] leaves = new boolean[source.getWidth()][source.getHeight()];
		boolean[][] stem = new boolean[source.getWidth()][source.getHeight()];
		for (int y = 0; y < source.getHeight(); y++) {
			for (int x = 0; x < source.getWidth(); x++) {
				int argb = source.getRGB(x, y);
				boolean green = ((argb >> 8) & 0xFF) > ((argb >> 16) & 0xFF) + 20;
				leaves[x][y] = argb >>> 24 > 0 && green;
				stem[x][y] = argb >>> 24 > 0 && !green;
			}
		}
		return recolor(recolor(source, RUBBER_LEAVES, leaves), RUBBER_BARK, stem);
	}

	/** Like {@link #recolor(String, int[])} for a texture of {@code blocks} × {@code blocks} times 16 pixels. */
	private BufferedImage recolorLarge(String vanillaPath, int blocks, int[] palette) {
		BufferedImage read = source.apply(vanillaPath);
		if (read == null) {
			throw new IllegalStateException("Vanilla texture not found: " + vanillaPath);
		}
		BufferedImage image = resize(copy(read), 16 * blocks * scale);
		boolean[][] mask = new boolean[image.getWidth()][image.getHeight()];
		for (int y = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++) {
				mask[x][y] = image.getRGB(x, y) >>> 24 > 0;
			}
		}
		return recolor(image, palette, mask);
	}

	/** Seamless value noise in 0..1 on the 16-pixel grid with {@code cell}-pixel cells. */
	private static double noise(double x, double y, int cell, int seed) {
		int period = 16 / cell;
		double fx = x / cell;
		double fy = y / cell;
		int ix = (int) Math.floor(fx);
		int iy = (int) Math.floor(fy);
		double tx = fx - ix;
		double ty = fy - iy;
		tx = tx * tx * (3 - 2 * tx);
		ty = ty * ty * (3 - 2 * ty);
		double top = hash(Math.floorMod(ix, period), Math.floorMod(iy, period), seed) * (1 - tx)
			+ hash(Math.floorMod(ix + 1, period), Math.floorMod(iy, period), seed) * tx;
		double bottom = hash(Math.floorMod(ix, period), Math.floorMod(iy + 1, period), seed) * (1 - tx)
			+ hash(Math.floorMod(ix + 1, period), Math.floorMod(iy + 1, period), seed) * tx;
		return top * (1 - ty) + bottom * ty;
	}

	private static double hash(int x, int y, int seed) {
		int h = x * 374761393 + y * 668265263 + seed * 1274126177;
		h = (h ^ (h >>> 13)) * 1274126177;
		return ((h ^ (h >>> 16)) & 0xFFFF) / 65535.0;
	}

	/** Cream stone with soft blotches, light diagonal veins and a few dark flecks, in the style of Project Red's marble. */
	private static BufferedImage marble() {
		BufferedImage out = blank();
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				double t = 0.32 + 0.4 * noise(x, y, 4, 11) + 0.16 * hash(x, y, 5);
				double vein = Math.floorMod(x + y + (int) Math.round(3 * noise(x, y, 8, 3)), 16);
				if ((vein == 4 || vein == 12) && noise(x, y, 4, 7) > 0.5) {
					t = 0.85;
				} else if (vein == 5 || vein == 13) {
					t -= 0.12;
				}
				if (hash(x, y, 21) > 0.975) {
					t -= 0.2;
				}
				put(out, x, y, MARBLE, t);
			}
		}
		return out;
	}

	/** Dark volcanic rock with a fine grain and small gas bubbles lit on their lower edge. */
	private static BufferedImage basalt() {
		BufferedImage out = blank();
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				double t = 0.22 + 0.36 * noise(x, y, 4, 31) + 0.22 * hash(x, y, 9);
				if (hash(x, y, 77) > 0.955) {
					t = 0.0;
				} else if (hash(x, Math.floorMod(y - 1, 16), 77) > 0.955) {
					t = 0.95;
				}
				put(out, x, y, BASALT, t);
			}
		}
		return out;
	}

	/** Metal eaten by rust in blotches; {@code share} of the surface at most. */
	/**
	 * Rusty plating: a corrugated steel sheet. Ribs run down the sheet, rust runs down from the overlap and the rivets at the
	 * top in streaks, and some ribs are still grey.
	 */
	private static BufferedImage corrugated() {
		BufferedImage image = blank();
		double[] rib = {0.78, 0.6, 0.3, 0.5};
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				double shade = rib[x % 4];
				double streak = noise(x * 1.0, y * 0.25, 4, 57) * 0.75 + hash(x, 0, 21) * 0.25 + (15 - y) * 0.012;
				if (y == 0) {
					put(image, x, y, RUST, 0.08);
				} else if (y == 1 && x % 8 == 1) {
					put(image, x, y, RUST, 0.15);
				} else if (streak > 0.66) {
					put(image, x, y, RUST, Math.min(0.95, shade * 0.85 + hash(x, y, 33) * 0.12));
				} else {
					put(image, x, y, CASING, shade * 0.9 + hash(x, y, 34) * 0.06);
				}
			}
		}
		return image;
	}

	/** A dead machine: its casing with a control panel, a cracked gauge and a dark vent, streaked with rust. */
	private static BufferedImage derelict(BufferedImage casing) {
		for (int y = 2; y <= 8; y++) {
			for (int x = 2; x <= 13; x++) {
				boolean frame = y == 2 || y == 8 || x == 2 || x == 13;
				put(casing, x, y, COAL, frame ? (y == 8 || x == 13 ? 0.7 : 0.1) : 0.3);
			}
		}
		for (int y = 3; y <= 7; y++) {
			for (int x = 3; x <= 7; x++) {
				double r = Math.hypot(x - 5, y - 5);
				if (r <= 2.3) {
					put(casing, x, y, r > 1.6 ? IRON : GLASS_FIBRE, r > 1.6 ? 0.5 : 0.55);
				}
			}
		}
		put(casing, 5, 5, COAL, 0.0);
		put(casing, 6, 4, RUST, 0.2);
		put(casing, 4, 6, COAL, 0.2);
		put(casing, 10, 4, RED_ALLOY, 0.35);
		put(casing, 11, 4, COAL, 0.5);
		put(casing, 10, 6, COAL, 0.5);
		put(casing, 11, 6, COAL, 0.5);
		for (int y = 10; y <= 13; y++) {
			for (int x = 3; x <= 12; x++) {
				put(casing, x, y, COAL, y % 2 == 0 ? 0.05 : 0.45);
			}
		}
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				double streak = noise(x * 1.0, y * 0.3, 4, 77) * 0.8 + hash(x, 0, 23) * 0.2 + (15 - y) * 0.01;
				if (streak > 0.74) {
					put(casing, x, y, RUST, 0.3 + hash(x, y, 35) * 0.45);
				}
			}
		}
		return casing;
	}

	private static BufferedImage rust(BufferedImage metal, double share) {
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				double amount = noise(x, y, 4, 57) * 0.7 + hash(x, y, 13) * 0.3;
				if (amount > 1 - share) {
					put(metal, x, y, RUST, 0.2 + 0.6 * hash(x, y, 91) * noise(x, y, 8, 3) + 0.15 * (amount - 1 + share));
				} else if (amount > 0.92 - share) {
					shadeCell(metal, x, y, 0.75);
				}
			}
		}
		return metal;
	}

	/** Two courses of bricks cut from {@code stone}: light top and left edges, dark bottom edges and joints. */
	private static BufferedImage bricks(BufferedImage stone, int[] palette, int joint) {
		int[] joints = {joint, joint};
		for (int y = 0; y < 16; y++) {
			int row = y % 8;
			for (int x = 0; x < 16; x++) {
				int column = Math.floorMod(x + (y < 8 ? 0 : 8), 16);
				if (row == 7 || column == 15) {
					put(stone, x, y, joints, 0.5);
				} else if (row == 0 || column == 0) {
					put(stone, x, y, palette, 0.95);
				} else if (row == 6 || column == 14) {
					put(stone, x, y, palette, 0.12);
				}
			}
		}
		return stone;
	}

	// ---------------------------------------------------------------- redstone (Phase 7)

	static final int[] WIRE_GREY = {0x8a8a8a, 0xb4b4b4, 0xdcdcdc, 0xffffff};
	static final int[] CABLE_GREY = {0x1e1e22, 0x34343a, 0x4c4c54, 0x6a6a74};

	private void redstone(List<Job> jobs) {
		// greyscale, tinted per wire through vertex colours by the part host model
		jobs.add(block("wire", () -> {
			BufferedImage image = blank();
			for (int y = 0; y < 16; y++) {
				for (int x = 0; x < 16; x++) {
					put(image, x, y, WIRE_GREY, 0.6 + ((x * 7 + y * 3) % 5 - 2) * 0.04);
				}
			}
			return image;
		}));
		jobs.add(item("red_alloy_wire", () -> wireCoil(RED_ALLOY, null)));
		jobs.add(item("bundled_cable", () -> bundledCoil(null)));
		for (net.minecraft.world.item.DyeColor color : net.minecraft.world.item.DyeColor.values()) {
			int[] palette = dyePalette(color);
			jobs.add(item(color.getName() + "_insulated_wire", () -> wireCoil(palette, RED_ALLOY)));
			jobs.add(item(color.getName() + "_bundled_cable", () -> bundledCoil(palette)));
			jobs.add(block("lamp_" + color.getName(), () -> lamp(palette, false)));
			jobs.add(block("lamp_" + color.getName() + "_on", () -> lamp(palette, true)));
		}
		for (int value = 0; value < 16; value++) {
			int digit = value;
			jobs.add(block("segment_display_" + Integer.toHexString(value), () -> segmentDigit(digit)));
		}
		for (dev.hemicraft.redstone.gate.GateKind kind : dev.hemicraft.redstone.gate.GateKind.values()) {
			jobs.add(block("gate_" + kind.id(), () -> gateTop(kind.label(), false)));
			jobs.add(item(kind.id() + "_gate", () -> gateTop(kind.label(), true)));
		}
		jobs.add(item("circuit_plate", () -> plate(STONE)));
		jobs.add(item("screwdriver", HCTextureProvider::screwdriver));
		jobs.add(item("multimeter", HCTextureProvider::multimeter));
		jobs.add(item("settings_card", HCTextureProvider::settingsCard));
		jobs.add(item("facade", HCTextureProvider::facade));
		jobs.add(item("paintbrush", HCTextureProvider::paintbrush));
		jobs.add(item("paintbrush_paint", HCTextureProvider::paintbrushPaint));
	}

	private static final int[] BRISTLE = {0x5e4a2c, 0x8f774c, 0xc0a774, 0xe6d6a8};
	private static final int[] PAINT = {0x7a7a7a, 0xaaaaaa, 0xdcdcdc, 0xffffff};

	/** Facade: a square stone plate seen slightly from the side, its thickness showing on the right and bottom. */
	static BufferedImage facade() {
		BufferedImage image = blank();
		for (int y = 2; y <= 13; y++) {
			for (int x = 2; x <= 13; x++) {
				boolean depth = x == 13 || y == 13;
				boolean edge = x == 2 || y == 2 || x == 12 || y == 12;
				put(image, x, y, STONE, depth ? 0.12 : edge ? 0.35 : 0.62 - ((x * 7 + y * 3) % 5) * 0.03);
			}
		}
		return image;
	}

	/** Paintbrush: wooden handle, iron ferrule and clean bristles, diagonal like a tool. */
	static BufferedImage paintbrush() {
		BufferedImage image = blank();
		for (int i = 0; i < 6; i++) {
			put(image, 2 + i, 13 - i, HANDLE, 0.5);
			put(image, 3 + i, 13 - i, HANDLE, 0.8);
		}
		put(image, 8, 7, IRON, 0.5);
		put(image, 9, 7, IRON, 0.8);
		put(image, 9, 6, IRON, 0.6);
		paintBristles(image, BRISTLE);
		return image;
	}

	/** The paint on a dipped brush's bristles, white so the item model can tint it to the dye colour. */
	static BufferedImage paintbrushPaint() {
		BufferedImage image = blank();
		paintBristles(image, PAINT);
		return image;
	}

	private static void paintBristles(BufferedImage image, int[] palette) {
		for (int i = 0; i < 4; i++) {
			put(image, 10 + i, 6 - i, palette, 0.45);
			put(image, 10 + i, 5 - i, palette, 0.75);
			put(image, 11 + i, 6 - i, palette, 0.6);
		}
		put(image, 14, 2, palette, 0.9);
	}

	/** 3x5 pixel letters for gate labels, rows top to bottom. */
	private static final Map<Character, String[]> FONT = Map.ofEntries(
		Map.entry('A', new String[] {"###", "#.#", "###", "#.#", "#.#"}),
		Map.entry('B', new String[] {"##.", "#.#", "##.", "#.#", "##."}),
		Map.entry('C', new String[] {"###", "#..", "#..", "#..", "###"}),
		Map.entry('D', new String[] {"##.", "#.#", "#.#", "#.#", "##."}),
		Map.entry('E', new String[] {"###", "#..", "##.", "#..", "###"}),
		Map.entry('F', new String[] {"###", "#..", "##.", "#..", "#.."}),
		Map.entry('G', new String[] {"###", "#..", "#.#", "#.#", "###"}),
		Map.entry('I', new String[] {"###", ".#.", ".#.", ".#.", "###"}),
		Map.entry('L', new String[] {"#..", "#..", "#..", "#..", "###"}),
		Map.entry('M', new String[] {"#.#", "###", "###", "#.#", "#.#"}),
		Map.entry('N', new String[] {"##.", "#.#", "#.#", "#.#", "#.#"}),
		Map.entry('O', new String[] {"###", "#.#", "#.#", "#.#", "###"}),
		Map.entry('P', new String[] {"###", "#.#", "###", "#..", "#.."}),
		Map.entry('Q', new String[] {"###", "#.#", "#.#", "###", "..#"}),
		Map.entry('R', new String[] {"##.", "#.#", "##.", "#.#", "#.#"}),
		Map.entry('S', new String[] {"###", "#..", "###", "..#", "###"}),
		Map.entry('T', new String[] {"###", ".#.", ".#.", ".#.", ".#."}),
		Map.entry('U', new String[] {"#.#", "#.#", "#.#", "#.#", "###"}),
		Map.entry('X', new String[] {"#.#", "#.#", ".#.", "#.#", "#.#"}),
		Map.entry('Y', new String[] {"#.#", "#.#", ".#.", ".#.", ".#."}));

	/**
	 * Gate top: a smooth stone plate with the gate's label and an arrow at the front edge (texture top). The item adds
	 * red alloy stubs at the edges like the placed gate.
	 */
	static BufferedImage gateTop(String label, boolean item) {
		BufferedImage image = blank();
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				boolean border = x == 0 || y == 0 || x == 15 || y == 15;
				put(image, x, y, STONE, border ? 0.3 : 0.62 + ((x * 5 + y * 3) % 4 - 1.5) * 0.03);
			}
		}
		put(image, 7, 3, RED_ALLOY, 0.3);
		put(image, 8, 3, RED_ALLOY, 0.3);
		for (int x = 6; x <= 9; x++) {
			put(image, x, 4, RED_ALLOY, 0.3);
		}
		int width = label.length() * 4 - 1;
		int x0 = (16 - width) / 2;
		for (int i = 0; i < label.length(); i++) {
			String[] glyph = FONT.get(label.charAt(i));
			if (glyph == null) {
				throw new IllegalArgumentException("No glyph for " + label.charAt(i));
			}
			for (int row = 0; row < 5; row++) {
				for (int col = 0; col < 3; col++) {
					if (glyph[row].charAt(col) == '#') {
						put(image, x0 + i * 4 + col, 7 + row, RED_ALLOY, 0.25);
					}
				}
			}
		}
		if (item) {
			for (int i = 0; i < 3; i++) {
				put(image, 7 + i % 2, i, RED_ALLOY, 0.7);
				put(image, 7 + i % 2, 15 - i, RED_ALLOY, 0.7);
				put(image, i, 7 + i % 2, RED_ALLOY, 0.7);
				put(image, 15 - i, 7 + i % 2, RED_ALLOY, 0.7);
			}
		}
		return image;
	}

	/** Coloured lamp: a dark frame, glass dim when off and bright with a pale centre when on. */
	static BufferedImage lamp(int[] palette, boolean on) {
		BufferedImage image = blank();
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				boolean frame = x == 0 || y == 0 || x == 15 || y == 15;
				if (frame) {
					put(image, x, y, STONE, 0.25);
					continue;
				}
				double dx = x - 7.5;
				double dy = y - 7.5;
				double r = Math.sqrt(dx * dx + dy * dy) / 10.0;
				boolean cross = x == 7 || x == 8 || y == 7 || y == 8;
				double t = on ? 1.0 - r * 0.45 : 0.22 - r * 0.1 + (cross ? 0.06 : 0);
				put(image, x, y, palette, t);
			}
		}
		return image;
	}

	/** Lit segments a–g (bits 0–6) of the hexadecimal digits 0–F. */
	private static final int[] SEGMENTS = {0x3F, 0x06, 0x5B, 0x4F, 0x66, 0x6D, 0x7D, 0x07, 0x7F, 0x6F, 0x77, 0x7C, 0x39, 0x5E, 0x79, 0x71};

	/** Seven-segment display front: stone frame, dark glass, red segments (unlit ones faintly visible). */
	static BufferedImage segmentDigit(int digit) {
		BufferedImage image = blank();
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				if (x == 0 || y == 0 || x == 15 || y == 15) {
					put(image, x, y, STONE, 0.25);
				} else {
					set(image, x, y, 0xFF161011);
				}
			}
		}
		// segment a..g as {x0, y0, x1, y1}
		int[][] boxes = {{5, 2, 10, 2}, {11, 3, 11, 7}, {11, 9, 11, 12}, {5, 13, 10, 13}, {4, 9, 4, 12}, {4, 3, 4, 7}, {5, 8, 10, 8}};
		for (int segment = 0; segment < 7; segment++) {
			boolean lit = (SEGMENTS[digit] >> segment & 1) != 0;
			int[] b = boxes[segment];
			for (int y = b[1]; y <= b[3]; y++) {
				for (int x = b[0]; x <= b[2]; x++) {
					set(image, x, y, lit ? 0xFFFF3A24 : 0xFF3A1412);
				}
			}
		}
		return image;
	}

	private static final int[] HANDLE = {0x4a0a0a, 0x8a1a1a, 0xc83030, 0xf06060};

	/** Screwdriver: red handle at the bottom left, steel shaft to the top right. */
	static BufferedImage screwdriver() {
		BufferedImage image = blank();
		for (int i = 0; i < 5; i++) {
			put(image, 2 + i, 13 - i, HANDLE, 0.55);
			put(image, 3 + i, 13 - i, HANDLE, 0.85);
			put(image, 2 + i, 12 - i, HANDLE, 0.3);
		}
		for (int i = 0; i < 6; i++) {
			put(image, 7 + i, 8 - i, IRON, 0.75 - i * 0.04);
		}
		put(image, 13, 2, IRON, 0.4);
		return image;
	}

	private static final int[] METER_BODY = {0x5a4400, 0x9a7800, 0xd8b020, 0xf8e070};

	/** A card with three sliders. */
	static BufferedImage settingsCard() {
		BufferedImage image = blank();
		for (int y = 3; y <= 13; y++) {
			for (int x = 2; x <= 13; x++) {
				if (x + 13 - y < 2 + 1 || x == 13 && y == 3) {
					continue;
				}
				boolean edge = x == 2 || x == 13 || y == 3 || y == 13;
				put(image, x, y, METER_BODY, edge ? 0.2 : 0.75 - (y - 3) * 0.02);
			}
		}
		for (int line = 0; line < 3; line++) { // three sliders
			for (int x = 4; x <= 11; x++) {
				put(image, x, 5 + line * 3, STONE, 0.15);
			}
			put(image, 5 + line * 5 % 6, 5 + line * 3, RED_ALLOY, 0.9);
			put(image, 6 + line * 5 % 6, 5 + line * 3, RED_ALLOY, 0.7);
		}
		return image;
	}

	/** Multimeter: yellow body, dark screen with a red needle, two probe sockets. */
	static BufferedImage multimeter() {
		BufferedImage image = blank();
		for (int y = 2; y <= 14; y++) {
			for (int x = 3; x <= 12; x++) {
				boolean edge = x == 3 || x == 12 || y == 2 || y == 14;
				put(image, x, y, METER_BODY, edge ? 0.25 : 0.65 - (y - 2) * 0.015);
			}
		}
		for (int y = 4; y <= 7; y++) {
			for (int x = 5; x <= 10; x++) {
				put(image, x, y, STONE, 0.1);
			}
		}
		put(image, 6, 6, RED_ALLOY, 0.8);
		put(image, 7, 5, RED_ALLOY, 0.8);
		put(image, 8, 5, RED_ALLOY, 0.8);
		put(image, 6, 12, RED_ALLOY, 0.6);
		put(image, 9, 12, STONE, 0.05);
		put(image, 7, 10, STONE, 0.3);
		put(image, 8, 10, STONE, 0.3);
		return image;
	}

	static int[] dyePalette(net.minecraft.world.item.DyeColor color) {
		int rgb = CommonColors.TEXTURE_TINT_COLORS.pick(color) & 0xFFFFFF;
		return new int[] {scale(rgb, 0.45), scale(rgb, 0.7), rgb, scale(rgb, 1.25)};
	}

	private static int scale(int rgb, double f) {
		int r = Math.min(255, (int) ((rgb >> 16 & 0xFF) * f));
		int g = Math.min(255, (int) ((rgb >> 8 & 0xFF) * f));
		int b = Math.min(255, (int) ((rgb & 0xFF) * f));
		return r << 16 | g << 8 | b;
	}

	/** A coil of wire: three loops; insulated wires show the red alloy core at the cut end. */
	static BufferedImage wireCoil(int[] palette, int[] core) {
		BufferedImage image = blank();
		for (int loop = 0; loop < 3; loop++) {
			int cx = 5 + loop * 3;
			for (double a = 0; a < Math.PI * 2; a += 0.05) {
				int x = (int) Math.round(cx + Math.cos(a) * 3.2);
				int y = (int) Math.round(8 + Math.sin(a) * 5.2);
				if (x >= 0 && x < 16 && y >= 0 && y < 16) {
					put(image, x, y, palette, 0.45 + Math.sin(a) * -0.35 + loop * 0.05);
				}
			}
		}
		for (int i = 0; i < 3; i++) {
			put(image, 13 + i / 2, 12 + i, palette, 0.5);
		}
		if (core != null) {
			put(image, 14, 14, core, 0.8);
		}
		return image;
	}

	/** Bundled cable: a thick dark band with coloured stripes (neutral: grey stripes). */
	static BufferedImage bundledCoil(int[] stripe) {
		BufferedImage image = blank();
		for (int y = 4; y <= 11; y++) {
			for (int x = 1; x <= 14; x++) {
				boolean edge = y == 4 || y == 11;
				boolean stripeBand = stripe != null && (x + y) % 4 == 0;
				put(image, x, y, stripeBand ? stripe : CABLE_GREY, edge ? 0.2 : stripeBand ? 0.7 : 0.55 - Math.abs(y - 7.5) * 0.06);
			}
		}
		return image;
	}

	private static BufferedImage blank() {
		return new BufferedImage(16 * scale, 16 * scale, BufferedImage.TYPE_INT_ARGB);
	}

	/** Paints design-grid cell (x, y): one pixel at 16x, a {@code scale} x {@code scale} block above. */
	private static void put(BufferedImage image, int x, int y, int[] palette, double t) {
		set(image, x, y, 0xFF000000 | paletteColor(palette, t));
	}

	private static void set(BufferedImage image, int x, int y, int argb) {
		for (int dy = 0; dy < scale; dy++) {
			for (int dx = 0; dx < scale; dx++) {
				image.setRGB(x * scale + dx, y * scale + dy, argb);
			}
		}
	}

	/** The colour of design-grid cell (x, y) (its top-left pixel). */
	private static int get(BufferedImage image, int x, int y) {
		return image.getRGB(x * scale, y * scale);
	}

	/** Darkens every pixel of design-grid cell (x, y), keeping a pack's detail inside the cell. */
	private static void shadeCell(BufferedImage image, int x, int y, double factor) {
		for (int dy = 0; dy < scale; dy++) {
			for (int dx = 0; dx < scale; dx++) {
				image.setRGB(x * scale + dx, y * scale + dy, shade(image.getRGB(x * scale + dx, y * scale + dy), factor));
			}
		}
	}

	/** Copies the pixels of cell (sx, sy) of {@code from} with alpha above {@code minAlpha} to cell (x, y) of {@code to}. */
	private static void blit(BufferedImage to, int x, int y, BufferedImage from, int sx, int sy, int minAlpha) {
		for (int dy = 0; dy < scale; dy++) {
			for (int dx = 0; dx < scale; dx++) {
				int argb = from.getRGB(sx * scale + dx, sy * scale + dy);
				if ((argb >>> 24) > minAlpha) {
					to.setRGB(x * scale + dx, y * scale + dy, argb);
				}
			}
		}
	}

	/** Bevelled square plate. */
	static BufferedImage plate(int[] palette) {
		BufferedImage image = blank();
		for (int y = 2; y <= 13; y++) {
			for (int x = 2; x <= 13; x++) {
				double t;
				if (x == 2 || y == 2) {
					t = 0.95;
				} else if (x == 13 || y == 13) {
					t = 0.1;
				} else if (x == 3 || y == 3) {
					t = 0.75;
				} else if (x == 12 || y == 12) {
					t = 0.3;
				} else {
					t = 0.55 + (((x * 7 + y * 13) % 5) - 2) * 0.03 - (x + y - 16) * 0.012;
				}
				put(image, x, y, palette, t);
			}
		}
		return image;
	}

	/** Eight-tooth gear with a centre hole, lit from the top left. */
	static BufferedImage gear(int[] palette) {
		BufferedImage image = blank();
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				double dx = x - 7.5;
				double dy = y - 7.5;
				double r = Math.sqrt(dx * dx + dy * dy);
				double angle = Math.toDegrees(Math.atan2(dy, dx)) + 360.0;
				boolean tooth = r >= 5.0 && r < 7.6 && (angle % 45.0) < 22.5;
				boolean body = r >= 1.8 && r < 5.4;
				if (!tooth && !body) {
					continue;
				}
				double light = 0.55 - (dx + dy) * 0.035;
				if (r < 2.6) {
					light -= 0.3;
				} else if (r > 6.8 || (body && !tooth && r > 4.7)) {
					light -= 0.15;
				}
				put(image, x, y, palette, light);
			}
		}
		return image;
	}

	/** Forge hammer: iron head on a wooden handle, drawn diagonally like vanilla tools. */
	private BufferedImage forgeHammer() {
		BufferedImage image = blank();
		for (int i = 0; i < 10; i++) {
			int x = 2 + i;
			int y = 13 - i;
			put(image, x, y, WOOD, 0.35 + i * 0.03);
			if (x + 1 < 16) {
				put(image, x + 1, y, WOOD, 0.75);
			}
		}
		// head: a block perpendicular to the handle near the top right
		// a = along the head (perpendicular to the handle), b = along the handle
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				double a = ((x - 11.0) + (y - 4.0)) / 2.0;
				double b = ((x - 11.0) - (y - 4.0)) / 2.0;
				if (Math.abs(a) <= 3.0 && Math.abs(b) <= 1.3) {
					put(image, x, y, IRON, 0.6 - b * 0.3 - a * 0.05);
				}
			}
		}
		return image;
	}

	/** Open-end wrench: bronze handle with a C-shaped head at the top right. */
	private BufferedImage wrench() {
		return wrenchShape(BRONZE);
	}

	private static BufferedImage wrenchShape(int[] palette) {
		boolean[][] mask = new boolean[16][16];
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				double px = x + 0.5;
				double py = y + 0.5;
				boolean handle = segment(px, py, 4.0, 12.0, 10.5, 5.5) <= 1.25;
				double hx = px - 11.4;
				double hy = py - 4.6;
				double r = Math.hypot(hx, hy);
				// the jaw opens to the upper right; the slot is as wide as the hole in the middle
				boolean slot = (hx - hy) / Math.sqrt(2) > 0.5 && Math.abs(hx + hy) / Math.sqrt(2) < 1.1;
				boolean head = r <= 4.1 && r >= 1.3 && !slot;
				double tr = Math.hypot(px - 3.4, py - 12.6);
				boolean tail = tr <= 2.3 && tr >= 0.8;
				mask[y][x] = handle || head || tail;
			}
		}
		BufferedImage image = blank();
		sculpt(image, mask, palette, (x, y) -> 0.62 - (x + y - 15) * 0.012);
		return image;
	}

	/** Treetap: a small wooden cup with a spout. */
	private BufferedImage treetap() {
		return treetapShape(WOOD);
	}

	private static BufferedImage treetapShape(int[] palette) {
		boolean[][] wood = new boolean[16][16];
		boolean[][] drop = new boolean[16][16];
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				double px = x + 0.5;
				double py = y + 0.5;
				double along = Math.max(0, Math.min(1, ((px - 3.5) * 8 + (py - 6.0) * 3) / 73.0));
				boolean spile = segment(px, py, 3.5, 6.0, 11.5, 9.0) <= 2.3 - along * 1.2;
				boolean collar = Math.hypot(px - 3.5, py - 6.0) <= 3.1;
				wood[y][x] = spile || collar;
				drop[y][x] = !wood[y][x] && (Math.hypot(px - 12.6, py - 13.0) <= 1.3 || x == 12 && y == 11);
			}
		}
		BufferedImage image = blank();
		// wood grain runs along the spile
		sculpt(image, wood, palette, (x, y) -> 0.55 + 0.12 * Math.sin((y * 8 - x * 3) * 0.55));
		put(image, 3, 5, palette, 0.0);
		put(image, 3, 6, palette, 0.05);
		put(image, 12, 9, palette, 0.0);
		sculpt(image, drop, RESIN, (x, y) -> 0.75);
		return image;
	}

	/** Distance from (px, py) to the segment from (ax, ay) to (bx, by). */
	private static double segment(double px, double py, double ax, double ay, double bx, double by) {
		double dx = bx - ax;
		double dy = by - ay;
		double t = Math.max(0, Math.min(1, ((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy)));
		return Math.hypot(px - ax - t * dx, py - ay - t * dy);
	}

	/** Pixel-art shading of a shape: dark outline below and right, a light edge above and left, {@code base} inside. */
	private static void sculpt(BufferedImage image, boolean[][] mask, int[] palette, java.util.function.BiFunction<Integer, Integer, Double> base) {
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				if (!mask[y][x]) {
					continue;
				}
				boolean top = y == 0 || !mask[y - 1][x];
				boolean left = x == 0 || !mask[y][x - 1];
				boolean bottom = y == 15 || !mask[y + 1][x];
				boolean right = x == 15 || !mask[y][x + 1];
				double t = Math.max(0.15, Math.min(0.92, base.apply(x, y)));
				if (bottom || right) {
					t = 0.02;
				} else if (top || left) {
					t = Math.min(1.0, t + 0.3);
				}
				put(image, x, y, palette, t);
			}
		}
	}

	/** A round, glossy lump made of circles {x, y, radius}, lit from the upper left. */
	private static BufferedImage lump(int[] palette, double[][] circles, double gloss) {
		BufferedImage image = blank();
		double[][] shade = new double[16][16];
		boolean[][] mask = new boolean[16][16];
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				double best = -1;
				double light = 0;
				for (double[] c : circles) {
					double nx = (x + 0.5 - c[0]) / c[2];
					double ny = (y + 0.5 - c[1]) / c[2];
					double inside = 1 - (nx * nx + ny * ny);
					if (inside > best) {
						best = inside;
						double nz = Math.sqrt(Math.max(0, inside));
						light = -0.5 * nx - 0.6 * ny + 0.62 * nz;
					}
				}
				if (best > 0) {
					mask[y][x] = true;
					shade[y][x] = light > 0.86 ? 0.5 + gloss : 0.28 + 0.45 * light;
				}
			}
		}
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				if (mask[y][x]) {
					boolean edge = y == 15 || x == 15 || !mask[y + 1][x] || !mask[y][x + 1];
					put(image, x, y, palette, edge ? 0.0 : Math.min(1.0, shade[y][x]));
				}
			}
		}
		return image;
	}

	static final int[] SILICON_SHINE = {0x2c3038, 0x5a6270, 0x939cab, 0xdde3ec};

	/** A polished wafer: a round disc with a flat edge at the bottom and a light streak across it. */
	private static BufferedImage wafer(int[] palette) {
		BufferedImage image = blank();
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				double r = Math.hypot(x - 7.5, y - 7.5);
				if (r > 6.9 || y > 13) {
					continue;
				}
				boolean edge = r > 6.0 || y == 13;
				double streak = Math.abs((x - 7.5) + (y - 7.5));
				double t = edge ? (x + y < 15 ? 0.6 : 0.1) : streak < 1.2 ? 0.95 : streak < 2.6 ? 0.7 : 0.42 - (x + y - 15) * 0.012;
				put(image, x, y, palette, t);
			}
		}
		return image;
	}

	/** A grown silicon crystal: a shiny cylinder lying across the slot, pointed at the top end where it left the melt. */
	private static BufferedImage boule(int[] palette) {
		BufferedImage image = blank();
		double ax = 3.0;
		double ay = 13.0;
		double bx = 12.5;
		double by = 3.5;
		double length = Math.hypot(bx - ax, by - ay);
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				double px = x + 0.5 - ax;
				double py = y + 0.5 - ay;
				double along = (px * (bx - ax) + py * (by - ay)) / length;
				double across = (-px * (by - ay) + py * (bx - ax)) / length;
				double radius = along < length * 0.72 ? 3.3 : 3.3 * (length - along) / (length * 0.28);
				if (along < 0 || along > length || radius < 0.9 || Math.abs(across) > radius) {
					continue;
				}
				double side = across / Math.max(0.5, radius);
				double t = Math.abs(across) > radius - 0.8 ? (side < 0 ? 0.55 : 0.08) : side < -0.25 && side > -0.65 ? 0.95 : 0.55 - side * 0.25;
				put(image, x, y, palette, t);
			}
		}
		return image;
	}

	static final int[] RUBBER_LUMP = {0x0a0a0c, 0x1f2024, 0x393b42, 0x70737c};
	static final int[] RESIN_DROP = {0x6a3200, 0xb86a08, 0xf0a828, 0xfff0a0};

	/** Sticky resin: a glossy drop of amber latex with a drip. */
	private static BufferedImage resin() {
		return lump(RESIN_DROP, new double[][] {{7.0, 10.0, 4.4}, {7.0, 6.2, 2.9}, {7.0, 3.6, 1.8}, {7.0, 1.8, 1.0}, {12.6, 13.2, 1.5}}, 0.5);
	}

	/** Rubber: a soft, dark, slightly squashed lump. */
	private static BufferedImage rubber() {
		return lump(RUBBER_LUMP, new double[][] {{8.0, 9.5, 5.4}, {4.6, 8.6, 3.4}, {11.6, 8.2, 3.6}, {8.0, 6.4, 3.4}}, 0.25);
	}

	// ---------------------------------------------------------------- electric tools (Phase 9)
	// Tools lie on the anti-diagonal: a = x - y runs from the head (15) to the grip (-15), d = x + y - 15 across it.

	static final int[] SCREEN_GREEN = {0x0a2a0a, 0x1a6a1a, 0x40c040, 0xb0ffb0};
	static final int[] SCREEN_BLUE = {0x0a1a3a, 0x1a4a9a, 0x4090e0, 0xb0e0ff};

	private void electricTools(List<Job> jobs) {
		jobs.add(item("mining_drill", () -> drill(IRON)));
		jobs.add(item("diamond_drill", () -> drill(DIAMOND)));
		jobs.add(item("chainsaw", HCTextureProvider::chainsaw));
		jobs.add(item("electric_wrench", () -> withBatteryBox(wrenchShape(IRON))));
		jobs.add(item("electric_treetap", () -> withBatteryBox(treetapShape(CASING))));
		jobs.add(item("od_scanner", () -> scanner(SCREEN_GREEN)));
		jobs.add(item("ov_scanner", () -> scanner(SCREEN_BLUE)));
		jobs.add(item("nano_saber", HCTextureProvider::nanoSaber));
		jobs.add(item("mining_laser", HCTextureProvider::miningLaser));
		jobs.add(item("wind_meter", HCTextureProvider::windMeter));
		jobs.add(item("wireless_terminal", HCTextureProvider::wirelessTerminal));
	}

	/** A casing barrel along the diagonal with a ruby lens at the muzzle and a rubber grip below. */
	private static BufferedImage miningLaser() {
		BufferedImage image = blank();
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				int a = x - y;
				int d = x + y - 15;
				if (a >= -6 && a <= 12 && Math.abs(d) <= 2) {
					boolean lens = a >= 10;
					put(image, x, y, lens ? RUBY : a % 5 == 0 ? ADVANCED_ALLOY : CASING, lens ? 0.9 - Math.abs(d) * 0.2 : 0.75 - d * 0.12);
				} else if (a >= -12 && a <= -7 && d >= 1 && d <= 4) {
					put(image, x, y, RUBBER, 0.55 - (d - 1) * 0.08);
				}
			}
		}
		return image;
	}

	/** A small casing box with a dial and a three-bladed propeller on a mast. */
	private static BufferedImage windMeter() {
		BufferedImage image = blank();
		for (int y = 8; y <= 15; y++) {
			for (int x = 4; x <= 11; x++) {
				boolean edge = x == 4 || x == 11 || y == 8 || y == 15;
				put(image, x, y, CASING, edge ? 0.15 : 0.7 - (x - 4) * 0.03);
			}
		}
		for (int x = 6; x <= 9; x++) {
			put(image, x, 11, SCREEN_BLUE, 0.6 + x % 2 * 0.3);
		}
		put(image, 7, 7, IRON, 0.5);
		put(image, 7, 6, IRON, 0.6);
		int[][] blades = {{7, 1}, {7, 2}, {7, 3}, {3, 6}, {4, 5}, {5, 5}, {11, 6}, {10, 5}, {9, 5}};
		for (int[] blade : blades) {
			put(image, blade[0], blade[1], IRON, 0.95);
		}
		put(image, 7, 4, CASING, 0.3);
		put(image, 6, 4, IRON, 0.8);
		put(image, 8, 4, IRON, 0.8);
		return image;
	}

	/** A hand-held terminal: casing frame, a screen of coloured things, an antenna. */
	private static BufferedImage wirelessTerminal() {
		BufferedImage image = blank();
		int[][] things = {SCREEN_GREEN, RUBY, GOLD, SCREEN_BLUE};
		for (int y = 4; y <= 15; y++) {
			for (int x = 3; x <= 12; x++) {
				boolean edge = x == 3 || x == 12 || y == 4 || y == 15;
				boolean screen = x >= 5 && x <= 10 && y >= 6 && y <= 11;
				if (screen) {
					boolean thing = (x - 5) % 3 != 2 && (y - 6) % 3 != 2;
					put(image, x, y, thing ? things[((x - 5) / 3 + (y - 6) / 3 * 2) % 4] : CASING, thing ? 0.7 : 0.05);
				} else {
					put(image, x, y, CASING, edge ? 0.15 : 0.65 - (x - 3) * 0.02);
				}
			}
		}
		put(image, 6, 13, RED_ALLOY, 0.8);
		put(image, 9, 13, SCREEN_GREEN, 0.8);
		for (int y = 0; y <= 3; y++) {
			put(image, 11, y, IRON, 0.5 + y * 0.1);
		}
		put(image, 11, 0, RUBY, 0.9);
		return image;
	}

	/** A glowing green blade with a bright core, a carbon guard and a rubber grip. */
	private static BufferedImage nanoSaber() {
		BufferedImage image = blank();
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				int a = x - y;
				int d = x + y - 15;
				if (a >= -2 && a <= 14 && Math.abs(d) <= 1) {
					put(image, x, y, SCREEN_GREEN, d == 0 ? 0.98 : 0.6 + (a % 3 == 0 ? 0.08 : 0));
				} else if (a >= -4 && a <= -3 && Math.abs(d) <= 3) {
					put(image, x, y, CASING, Math.abs(d) == 3 ? 0.35 : 0.8);
				} else if (a >= -12 && a <= -5 && Math.abs(d) <= 1) {
					put(image, x, y, RUBBER, 0.6 - d * 0.2);
				}
			}
		}
		return image;
	}

	/** Casing body with a red stripe, rubber grip and a spiral bit of {@code bit}. */
	private static BufferedImage drill(int[] bit) {
		BufferedImage image = blank();
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				int a = x - y;
				int d = x + y - 15;
				if (a >= 7 && Math.abs(d) <= (15 - a) / 3.0 + 0.5) {
					put(image, x, y, bit, Math.floorMod(a + d, 4) == 1 ? 0.95 : 0.55 - d * 0.08);
				} else if (a >= -5 && a < 7 && Math.abs(d) <= 3) {
					put(image, x, y, a == 0 || a == 1 ? RED_ALLOY : CASING, Math.abs(d) == 3 ? 0.15 : 0.75 - d * 0.08);
				} else if (a >= -13 && a < -5 && Math.abs(d) <= 1) {
					put(image, x, y, RUBBER, 0.6 - d * 0.2);
				}
			}
		}
		return image;
	}

	/** Casing body, rubber grip and a long steel bar with teeth along both edges. */
	private static BufferedImage chainsaw() {
		BufferedImage image = blank();
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				int a = x - y;
				int d = x + y - 15;
				if (a >= 4 && a <= 15 && Math.abs(d) <= 2) {
					boolean tooth = Math.abs(d) == 2;
					if (!tooth || Math.floorMod(a, 4) == 0) {
						put(image, x, y, IRON, tooth ? 0.25 : 0.8 - Math.abs(d) * 0.2);
					}
				} else if (a >= -4 && a < 4 && Math.abs(d) <= 3) {
					put(image, x, y, a == -1 || a == 0 ? RED_ALLOY : CASING, Math.abs(d) == 3 ? 0.15 : 0.75 - d * 0.08);
				} else if (a >= -12 && a < -4 && Math.abs(d) <= 1) {
					put(image, x, y, RUBBER, 0.6 - d * 0.2);
				}
			}
		}
		return image;
	}

	/** A small battery box with a red light in the bottom left corner (electric versions of hand tools). */
	private static BufferedImage withBatteryBox(BufferedImage image) {
		for (int y = 11; y <= 15; y++) {
			for (int x = 0; x <= 4; x++) {
				boolean edge = x == 0 || x == 4 || y == 11 || y == 15;
				put(image, x, y, CASING, edge ? 0.15 : 0.7);
			}
		}
		put(image, 2, 13, RED_ALLOY, 0.9);
		return image;
	}

	/** Hand-held scanner: casing body, a screen with a scan line, two buttons. */
	private static BufferedImage scanner(int[] screen) {
		BufferedImage image = blank();
		for (int y = 1; y <= 14; y++) {
			for (int x = 4; x <= 11; x++) {
				boolean edge = x == 4 || x == 11 || y == 1 || y == 14;
				put(image, x, y, CASING, edge ? 0.15 : 0.7 - (x - 4) * 0.03);
			}
		}
		for (int y = 3; y <= 8; y++) {
			for (int x = 6; x <= 9; x++) {
				put(image, x, y, screen, y == 5 ? 0.95 : 0.25 + ((x + y) % 3 == 0 ? 0.3 : 0));
			}
		}
		put(image, 6, 11, RED_ALLOY, 0.8);
		put(image, 9, 11, screen, 0.8);
		return image;
	}

	// ---------------------------------------------------------------- components, armour and packs (Phase 9)

	static final int[] MIXED_METAL = {0x4a3a2a, 0x8a7a62, 0xbab0a0, 0xe8e4dc};
	static final int[] ADVANCED_ALLOY = {0x2e2e3c, 0x5c5c74, 0x9090a8, 0xd0d0e0};
	static final int[] IRIDIUM = {0x34343e, 0x7c7c8c, 0xc4c4d0, 0xffffff};
	static final int[] NANO = {0x15151c, 0x2a2a36, 0x464658, 0x7a7a94};
	static final int[] QUANTUM = {0x24323e, 0x4a6474, 0x88a8b8, 0xd0e8f0};
	static final int[] UU_MATTER = {0x2a0838, 0x5a1478, 0x9a30c0, 0xe0a0ff};

	/** Mass fabricator: a purple matter orb, glowing while it works. */
	private static void matterOrb(BufferedImage image, boolean active) {
		for (int y = 4; y <= 11; y++) {
			for (int x = 4; x <= 11; x++) {
				double dx = x - 7.5;
				double dy = y - 7.5;
				double r = Math.sqrt(dx * dx + dy * dy);
				if (r <= 3.6) {
					double light = 1.0 - r / 3.6 - (dx + dy) * 0.04;
					put(image, x, y, UU_MATTER, active ? 0.45 + light * 0.55 : 0.1 + light * 0.35);
				}
			}
		}
	}

	private void components(List<Job> jobs) {
		jobs.add(item("mixed_metal_ingot", () -> recolor("item/iron_ingot", MIXED_METAL)));
		jobs.add(item("advanced_alloy", () -> plate(ADVANCED_ALLOY)));
		jobs.add(item("raw_carbon_fibre", () -> recolor("item/string", COAL)));
		jobs.add(item("raw_carbon_mesh", () -> recolor("block/cobweb", COAL)));
		jobs.add(item("carbon_plate", () -> plate(COAL)));
		jobs.add(item("iridium_ore", () -> recolor("item/raw_iron", IRIDIUM)));
		jobs.add(item("iridium_plate", HCTextureProvider::iridiumPlate));
		jobs.add(item("uu_matter", () -> recolor("item/slime_ball", UU_MATTER)));
	}

	// ---------------------------------------------------------------- nuclear (Phase 9, ADR-0023)

	static final int[] MOX = {0x3a1a0a, 0x7a3a10, 0xc07020, 0xf0c060};
	static final int[] DEPLETED = {0x1e2418, 0x343e2a, 0x4e5a40, 0x6e7a5e};
	static final int[] DEPLETED_MOX = {0x241a14, 0x3e2e22, 0x5a4434, 0x7a6450};
	static final int[] COOLANT = {0x0a3a4a, 0x14708a, 0x30b0d0, 0x90e8f8};
	static final int[] PLUTONIUM = {0x1a2a10, 0x3a5a1a, 0x6a9a2a, 0xb0e060};

	private void nuclear(List<Job> jobs) {
		String[] fuels = {"uranium", "mox"};
		String[] sizes = {"", "dual_", "quad_"};
		for (String fuel : fuels) {
			for (int i = 0; i < sizes.length; i++) {
				int rods = 1 << i;
				int[] palette = fuel.equals("mox") ? MOX : URANIUM;
				int[] spent = fuel.equals("mox") ? DEPLETED_MOX : DEPLETED;
				jobs.add(item(sizes[i] + fuel + "_fuel_rod", () -> fuelRods(rods, palette)));
				jobs.add(item("depleted_" + sizes[i] + fuel + "_fuel_rod", () -> fuelRods(rods, spent)));
			}
		}
		jobs.add(item("neutron_reflector", () -> reflector(COPPER, TIN)));
		jobs.add(item("thick_neutron_reflector", () -> reflector(COPPER, LEAD)));
		jobs.add(item("iridium_neutron_reflector", () -> reflector(ADVANCED_ALLOY, IRIDIUM)));
		jobs.add(item("heat_vent", () -> vent(IRON)));
		jobs.add(item("reactor_heat_vent", () -> vent(COPPER)));
		jobs.add(item("overclocked_heat_vent", () -> vent(GOLD)));
		jobs.add(item("advanced_heat_vent", () -> vent(DIAMOND)));
		jobs.add(item("component_heat_vent", () -> vent(TIN)));
		jobs.add(item("heat_exchanger", () -> exchanger(COPPER)));
		jobs.add(item("advanced_heat_exchanger", () -> exchanger(LAPIS)));
		jobs.add(item("reactor_heat_exchanger", () -> exchanger(GLOW)));
		jobs.add(item("component_heat_exchanger", () -> exchanger(GOLD)));
		jobs.add(item("coolant_cell_10k", () -> battery(COOLANT, TIN)));
		jobs.add(item("coolant_cell_30k", () -> battery(COOLANT, IRON)));
		jobs.add(item("coolant_cell_60k", () -> battery(COOLANT, GOLD)));
		jobs.add(item("reactor_plating", () -> plate(LEAD)));
		jobs.add(item("heat_capacity_reactor_plating", () -> platingStripe(COPPER)));
		jobs.add(item("containment_reactor_plating", () -> platingStripe(ADVANCED_ALLOY)));
		jobs.add(item("plutonium", () -> recolor("item/glowstone_dust", PLUTONIUM)));
		jobs.add(block("reactor_chamber", () -> casingFrame(LEAD)));
		machineFront(jobs, "nuclear_reactor", HCTextureProvider::reactorCore);
	}

	/** Advanced casing with a glowing lapis ring (ADR-0025). */
	private BufferedImage teleporterPad() {
		BufferedImage image = casingFrame(MFSU);
		for (int y = 2; y <= 13; y++) {
			for (int x = 2; x <= 13; x++) {
				double r = Math.hypot(x - 7.5, y - 7.5);
				if (r <= 2.2) {
					put(image, x, y, DIAMOND, 0.95 - r * 0.15);
				} else if (r >= 3.3 && r <= 5.0) {
					put(image, x, y, LAPIS, 0.9 - (x + y - 15) * 0.03);
				}
			}
		}
		return image;
	}

	/** Handheld box with an antenna and a lapis button. */
	private static BufferedImage transmitter() {
		BufferedImage image = blank();
		for (int y = 6; y <= 14; y++) {
			for (int x = 4; x <= 10; x++) {
				boolean edge = x == 4 || x == 10 || y == 6 || y == 14;
				put(image, x, y, edge ? COAL : IRON, edge ? 0.4 : 0.75 - (x - 4) * 0.05);
			}
		}
		for (int y = 1; y <= 5; y++) {
			put(image, 9, y, IRON, 0.9);
		}
		put(image, 9, 1, GLOW, 0.95);
		for (int y = 8; y <= 9; y++) {
			for (int x = 6; x <= 8; x++) {
				put(image, x, y, LAPIS, 0.8);
			}
		}
		put(image, 6, 12, GLOW, 0.8);
		put(image, 8, 12, GLOW, 0.6);
		return image;
	}

	/** One, two or four lead-capped tubes with a window showing the fuel. */
	private static BufferedImage fuelRods(int rods, int[] fuel) {
		BufferedImage image = blank();
		int columns = rods == 1 ? 1 : 2;
		int length = rods == 4 ? 6 : 14;
		for (int r = 0; r < rods; r++) {
			int x0 = columns == 1 ? 6 : (r % 2 == 0 ? 3 : 9);
			int y0 = rods == 4 && r >= 2 ? 9 : 1;
			for (int y = y0; y < y0 + length; y++) {
				for (int x = x0; x < x0 + 4; x++) {
					boolean cap = y == y0 || y == y0 + length - 1;
					double t = 0.85 - (x - x0) * 0.2;
					if (cap) {
						put(image, x, y, LEAD, t);
					} else if (x == x0 || x == x0 + 3) {
						put(image, x, y, IRON, t - 0.1);
					} else {
						put(image, x, y, fuel, t + (y % 3 == 0 ? 0.1 : 0.0));
					}
				}
			}
		}
		return image;
	}

	/** Plate with a ring that bounces neutrons back. */
	private static BufferedImage reflector(int[] body, int[] ring) {
		BufferedImage image = plate(body);
		for (int y = 3; y <= 12; y++) {
			for (int x = 3; x <= 12; x++) {
				double r = Math.hypot(x - 7.5, y - 7.5);
				if (r >= 2.4 && r <= 4.2) {
					put(image, x, y, ring, 0.9 - (x + y - 15) * 0.04);
				}
			}
		}
		return image;
	}

	/** Iron frame with horizontal fins in the vent's colour. */
	private static BufferedImage vent(int[] fins) {
		BufferedImage image = plate(IRON);
		for (int y = 4; y <= 11; y++) {
			for (int x = 4; x <= 11; x++) {
				put(image, x, y, y % 2 == 0 ? fins : COAL, y % 2 == 0 ? 0.85 - x * 0.02 : 0.3);
			}
		}
		return image;
	}

	/** Plate with two opposite arrows (heat moving both ways). */
	private static BufferedImage exchanger(int[] accent) {
		BufferedImage image = plate(TIN);
		for (int i = 0; i < 7; i++) {
			put(image, 4 + i, 6, accent, 0.85);
			put(image, 5 + i, 9, accent, 0.6);
		}
		put(image, 9, 5, accent, 0.85);
		put(image, 9, 7, accent, 0.85);
		put(image, 6, 8, accent, 0.6);
		put(image, 6, 10, accent, 0.6);
		return image;
	}

	/** Lead plating with a coloured stripe. */
	private static BufferedImage platingStripe(int[] stripe) {
		BufferedImage image = plate(LEAD);
		for (int x = 3; x <= 12; x++) {
			put(image, x, 7, stripe, 0.85);
			put(image, x, 8, stripe, 0.55);
		}
		return image;
	}

	/** Reactor front: a 3×3 grid of fuel windows, glowing green while it runs. */
	private static void reactorCore(BufferedImage image, boolean active) {
		for (int gy = 0; gy < 3; gy++) {
			for (int gx = 0; gx < 3; gx++) {
				for (int y = 0; y < 2; y++) {
					for (int x = 0; x < 2; x++) {
						put(image, 4 + gx * 3 + x, 4 + gy * 3 + y, URANIUM, active ? 0.75 + x * 0.15 : 0.1 + x * 0.05);
					}
				}
			}
		}
	}

	/** Bevelled plate with a diamond-shaped iridium inlay. */
	private static BufferedImage iridiumPlate() {
		BufferedImage image = plate(ADVANCED_ALLOY);
		for (int y = 4; y <= 11; y++) {
			for (int x = 4; x <= 11; x++) {
				int d = Math.abs(x * 2 - 15) + Math.abs(y * 2 - 15);
				if (d <= 8) {
					put(image, x, y, IRIDIUM, d <= 2 ? 1.0 : 0.75 - d * 0.05);
				}
			}
		}
		return image;
	}

	private void armor(List<Job> jobs) {
		for (String suit : List.of("nano", "quantum")) {
			int[] palette = suit.equals("nano") ? NANO : QUANTUM;
			for (String piece : List.of("helmet", "chestplate", "leggings", "boots")) {
				jobs.add(item(suit + "_" + piece, () -> recolor("item/iron_" + piece, palette)));
			}
		}
		jobs.add(item("batpack", () -> pack(CASING, RED_ALLOY)));
		jobs.add(item("advanced_batpack", () -> pack(BRONZE, ELECTROTINE)));
		jobs.add(item("lappack", () -> pack(LAPIS, CRYSTAL)));
		jobs.add(item("electric_jetpack", HCTextureProvider::jetpack));
		jobs.add(item("field_backpack", () -> backpack(LEATHER, TIN)));
		jobs.add(item("engineers_backpack", () -> backpack(CANVAS, BRONZE)));
		jobs.add(item("carbon_backpack", () -> backpack(NANO, CRYSTAL)));
		jobs.add(item("magnet_module", () -> upgrade(RUBY, HCTextureProvider::magnetSymbol)));
		jobs.add(item("charging_module", () -> upgrade(GOLD, HCTextureProvider::boltSymbol)));
		jobs.add(item("compacting_module", () -> upgrade(COPPER, HCTextureProvider::pressSymbol)));
		jobs.add(item("feeding_module", () -> upgrade(PERIDOT, HCTextureProvider::canSymbol)));
		jobs.add(item("sorting_module", () -> upgrade(ELECTROTINE, HCTextureProvider::gridSymbol)));
	}

	/** Back pack icon: a box with two shoulder straps and a charge light. */
	private static BufferedImage pack(int[] body, int[] light) {
		BufferedImage image = blank();
		for (int y = 3; y <= 14; y++) {
			for (int x = 3; x <= 12; x++) {
				boolean edge = x == 3 || x == 12 || y == 3 || y == 14;
				put(image, x, y, body, edge ? 0.1 : 0.7 - (y - 3) * 0.03);
			}
		}
		for (int y = 1; y <= 3; y++) {
			put(image, 5, y, RUBBER, 0.5);
			put(image, 10, y, RUBBER, 0.5);
		}
		for (int x = 5; x <= 10; x++) {
			put(image, x, 8, body, 0.3);
		}
		put(image, 7, 11, light, 0.9);
		put(image, 8, 11, light, 0.9);
		return image;
	}

	static final int[] LEATHER = {0x4a2a18, 0x7a4a2a, 0xa0683c, 0xc08a58};
	static final int[] CANVAS = {0x2c3322, 0x4c5638, 0x6e7a52, 0x939f72};

	/** Backpack icon: a rounded bag with a flap, a buckle and a front pocket. */
	private static BufferedImage backpack(int[] cloth, int[] metal) {
		BufferedImage image = blank();
		for (int y = 2; y <= 14; y++) {
			int inset = y == 2 ? 2 : y == 3 || y == 14 ? 1 : 0;
			for (int x = 3 + inset; x <= 12 - inset; x++) {
				boolean edge = x == 3 + inset || x == 12 - inset || y == 2 || y == 14;
				put(image, x, y, cloth, edge ? 0.05 : y <= 6 ? 0.95 - (y - 3) * 0.06 : 0.62 - (y - 7) * 0.02);
			}
		}
		for (int x = 4; x <= 11; x++) {
			put(image, x, 7, cloth, 0.1); // edge of the flap
		}
		for (int y = 9; y <= 13; y++) {
			for (int x = 5; x <= 10; x++) {
				boolean edge = x == 5 || x == 10 || y == 9 || y == 13;
				put(image, x, y, cloth, edge ? 0.25 : 0.8);
			}
		}
		for (int side : new int[] {2, 13}) {
			for (int y = 8; y <= 12; y++) {
				put(image, side, y, cloth, 0.2);
			}
		}
		put(image, 7, 1, cloth, 0.2);
		put(image, 8, 1, cloth, 0.2);
		put(image, 7, 7, metal, 0.95);
		put(image, 8, 7, metal, 0.7);
		put(image, 7, 8, metal, 0.6);
		put(image, 8, 8, metal, 0.35);
		return image;
	}

	/** Horseshoe magnet with bright poles. */
	private static void magnetSymbol(SymbolCanvas c) {
		for (int y = 4; y <= 9; y++) {
			for (int x : new int[] {4, 5, 10, 11}) {
				c.dot(x, y, y <= 5 ? 1.0 : 0.5);
			}
		}
		for (int x = 5; x <= 10; x++) {
			c.dot(x, 10, 0.5);
			c.dot(x, 11, x == 5 || x == 10 ? 0.2 : 0.35);
		}
	}

	private static void boltSymbol(SymbolCanvas c) {
		int[] left = {8, 7, 6, 5, 7, 6, 5, 5};
		int[] right = {10, 9, 8, 10, 9, 8, 7, 6};
		for (int i = 0; i < 8; i++) {
			for (int x = left[i]; x <= right[i]; x++) {
				c.dot(x, 4 + i, x == left[i] ? 0.95 : 0.65);
			}
		}
	}

	/** Two plates pressing a block. */
	private static void pressSymbol(SymbolCanvas c) {
		for (int x = 4; x <= 11; x++) {
			c.dot(x, 4, 0.9);
			c.dot(x, 11, 0.4);
		}
		for (int y = 6; y <= 9; y++) {
			for (int x = 6; x <= 9; x++) {
				c.dot(x, y, x == 6 || y == 6 ? 1.0 : 0.6);
			}
		}
	}

	private static void canSymbol(SymbolCanvas c) {
		for (int y = 4; y <= 11; y++) {
			for (int x = 5; x <= 10; x++) {
				c.dot(x, y, y == 4 || y == 11 ? 0.2 : y >= 6 && y <= 9 ? 0.9 - (x - 5) * 0.08 : 0.45);
			}
		}
	}

	private static void gridSymbol(SymbolCanvas c) {
		for (int y = 4; y <= 11; y++) {
			for (int x = 4; x <= 11; x++) {
				if (x % 4 != 3 && y % 4 != 3) {
					c.dot(x, y, 0.9 - (x + y - 8) * 0.04);
				}
			}
		}
	}

	/** Two tanks side by side with nozzles. */
	private static BufferedImage jetpack() {
		BufferedImage image = blank();
		for (int tank = 0; tank < 2; tank++) {
			int left = tank == 0 ? 2 : 9;
			for (int y = 2; y <= 12; y++) {
				for (int x = left; x <= left + 4; x++) {
					boolean edge = x == left || x == left + 4 || y == 2 || y == 12;
					put(image, x, y, CASING, edge ? 0.1 : 0.85 - Math.abs(x - left - 2) * 0.2);
				}
			}
			put(image, left + 2, 5, RED_ALLOY, 0.9);
			for (int x = left + 1; x <= left + 3; x++) {
				put(image, x, 13, IRON, 0.4);
				put(image, x, 14, GLOW, x == left + 2 ? 1.0 : 0.6);
			}
		}
		for (int y = 4; y <= 9; y++) {
			put(image, 7, y, RUBBER, 0.5);
			put(image, 8, y, RUBBER, 0.5);
		}
		return image;
	}

	/** Worn textures ({@code textures/entity/equipment/<layer>/<id>.png}) and the equipment asset JSON files. */
	@SuppressWarnings("deprecation") // CachedOutput hashes with SHA-1 like vanilla providers
	private void equipment(CachedOutput output) {
		Map<String, BufferedImage> textures = new LinkedHashMap<>();
		Map<String, Boolean> assets = new LinkedHashMap<>();
		for (String suit : List.of("nano", "quantum")) {
			int[] palette = suit.equals("nano") ? NANO : QUANTUM;
			textures.put("humanoid/" + suit, recolorFull("entity/equipment/humanoid/iron", palette));
			textures.put("humanoid_leggings/" + suit, recolorFull("entity/equipment/humanoid_leggings/iron", palette));
			assets.put(suit, true);
		}
		textures.put("humanoid/batpack", packLayer(CASING, RED_ALLOY, false));
		textures.put("humanoid/advanced_batpack", packLayer(BRONZE, ELECTROTINE, false));
		textures.put("humanoid/lappack", packLayer(LAPIS, CRYSTAL, false));
		textures.put("humanoid/jetpack", packLayer(CASING, GLOW, true));
		textures.put("humanoid/field_backpack", packLayer(LEATHER, TIN, false));
		textures.put("humanoid/engineers_backpack", packLayer(CANVAS, BRONZE, false));
		textures.put("humanoid/carbon_backpack", packLayer(NANO, CRYSTAL, false));
		for (String pack : List.of("batpack", "advanced_batpack", "lappack", "jetpack", "field_backpack", "engineers_backpack", "carbon_backpack")) {
			assets.put(pack, false);
		}
		try {
			for (Map.Entry<String, BufferedImage> entry : textures.entrySet()) {
				ByteArrayOutputStream bytes = new ByteArrayOutputStream();
				ImageIO.write(entry.getValue(), "png", bytes);
				byte[] data = bytes.toByteArray();
				output.writeIfNeeded(equipmentTexturePath.file(dev.hemicraft.HeMiCraft.id(entry.getKey()), "png"), data,
					Hashing.sha1().hashBytes(data));
			}
			ByteArrayOutputStream engineer = new ByteArrayOutputStream();
			ImageIO.write(recolorFull("entity/villager/profession/armorer", OVERALL), "png", engineer);
			output.writeIfNeeded(professionTexturePath.file(dev.hemicraft.HeMiCraft.id("engineer"), "png"), engineer.toByteArray(),
				Hashing.sha1().hashBytes(engineer.toByteArray()));
			for (Map.Entry<String, Boolean> asset : assets.entrySet()) {
				String texture = "\"" + dev.hemicraft.HeMiCraft.MOD_ID + ":" + asset.getKey() + "\"";
				String json = "{\n  \"layers\": {\n    \"humanoid\": [{\"texture\": " + texture + "}]"
					+ (asset.getValue() ? ",\n    \"humanoid_leggings\": [{\"texture\": " + texture + "}]" : "") + "\n  }\n}\n";
				byte[] data = json.getBytes(java.nio.charset.StandardCharsets.UTF_8);
				output.writeIfNeeded(equipmentAssetPath.json(dev.hemicraft.HeMiCraft.id(asset.getKey())), data,
					Hashing.sha1().hashBytes(data));
			}
		} catch (IOException e) {
			throw new UncheckedIOException("Cannot write equipment textures", e);
		}
	}

	/** Like {@link #recolor(String, int[])} for a non-square vanilla texture, without cropping or caching. */
	private static BufferedImage recolorFull(String vanillaPath, int[] palette) {
		String resource = "assets/minecraft/textures/" + vanillaPath + ".png";
		try (InputStream in = HCTextureProvider.class.getClassLoader().getResourceAsStream(resource)) {
			BufferedImage source = readPng(java.util.Objects.requireNonNull(in, resource));
			boolean[][] mask = new boolean[source.getWidth()][source.getHeight()];
			for (int y = 0; y < source.getHeight(); y++) {
				for (int x = 0; x < source.getWidth(); x++) {
					mask[x][y] = (source.getRGB(x, y) >>> 24) > 0;
				}
			}
			return recolor(source, palette, mask);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/**
	 * A pack worn on the back, on the 64x32 humanoid layout: the box on the body's back face (32..39, 20..31), its
	 * sides on the body's side faces and two straps over the chest.
	 */
	private static BufferedImage packLayer(int[] body, int[] light, boolean jet) {
		BufferedImage image = new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB);
		for (int y = 20; y <= 31; y++) {
			for (int x = 32; x <= 39; x++) {
				boolean edge = x == 32 || x == 39 || y == 20 || y == 31;
				boolean gap = jet && (x == 35 || x == 36);
				put(image, x, y, gap ? RUBBER : body, edge ? 0.15 : gap ? 0.4 : 0.7 - (y - 20) * 0.02);
			}
			for (int x : new int[] {16, 17, 30, 31}) {
				put(image, x, y, body, 0.45);
			}
			put(image, 21, y, RUBBER, 0.5);
			put(image, 26, y, RUBBER, 0.5);
		}
		if (jet) {
			for (int x : new int[] {33, 34, 37, 38}) {
				put(image, x, 31, light, 1.0);
			}
		} else {
			put(image, 35, 23, light, 0.9);
			put(image, 36, 23, light, 0.9);
		}
		return image;
	}
}

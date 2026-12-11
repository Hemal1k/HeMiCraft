package dev.hemicraft.redstone;

import dev.hemicraft.core.item.LegacyItem;
import dev.hemicraft.HeMiCraft;
import dev.hemicraft.api.redstone.BundledApi;
import dev.hemicraft.core.registry.Reg;
import dev.hemicraft.core.registry.Tab;
import dev.hemicraft.redstone.gate.GateKind;
import dev.hemicraft.redstone.gate.GatePart;
import dev.hemicraft.redstone.lamp.LampBlock;
import dev.hemicraft.redstone.lamp.LightFixtureBlock;
import dev.hemicraft.redstone.part.PartBreaking;
import dev.hemicraft.redstone.tool.MultimeterItem;
import dev.hemicraft.redstone.part.PartHostBlock;
import dev.hemicraft.redstone.part.PartHostBlockEntity;
import dev.hemicraft.redstone.part.PartItem;
import dev.hemicraft.redstone.part.PartType;
import dev.hemicraft.redstone.wire.WireKind;
import dev.hemicraft.redstone.wire.WirePart;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import org.jspecify.annotations.Nullable;

/** Phase 7 content: Project Red style redstone on the own part system (docs/design/multipart.md). */
public final class RedstoneContent {
	public static final PartHostBlock PART_HOST = Reg.block("part_host", PartHostBlock::new,
		BlockBehaviour.Properties.of().strength(0.2F).sound(BlockSoundSets.STONE).noOcclusion().dynamicShape().noLootTable()
			.pushReaction(PushReaction.POPPED).isRedstoneConductor((state, level, pos) -> false)
			.isSuffocating((state, level, pos) -> false)
			.lightLevel(state -> state.getValue(PartHostBlock.LIGHT)),
		"Part Host", Reg.BlockModel.CUSTOM, null, null);

	public static final BlockEntityType<PartHostBlockEntity> PART_HOST_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
		HeMiCraft.id("part_host"), new BlockEntityType<>(PartHostBlockEntity::new, Set.<Block>of(PART_HOST)));

	// --- Project bench (ADR-0034) --------------------------------------------------------------------------------------
	public static final dev.hemicraft.redstone.bench.ProjectBenchBlock PROJECT_BENCH = Reg.block("project_bench",
		dev.hemicraft.redstone.bench.ProjectBenchBlock::new,
		BlockBehaviour.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.STONE).strength(2.5F).sound(BlockSoundSets.STONE),
		"Engineer's Bench", Reg.BlockModel.CUSTOM, Tab.REDSTONE);
	public static final BlockEntityType<dev.hemicraft.redstone.bench.ProjectBenchBlockEntity> PROJECT_BENCH_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, HeMiCraft.id("project_bench"),
		new BlockEntityType<>(dev.hemicraft.redstone.bench.ProjectBenchBlockEntity::new, Set.<Block>of(PROJECT_BENCH)));
	public static final net.minecraft.world.inventory.MenuType<dev.hemicraft.redstone.bench.ProjectBenchMenu> PROJECT_BENCH_MENU =
		Registry.register(BuiltInRegistries.MENU, HeMiCraft.id("project_bench"), new net.minecraft.world.inventory.MenuType<>(
			dev.hemicraft.redstone.bench.ProjectBenchMenu::new, net.minecraft.world.flag.FeatureFlags.VANILLA_SET));

	// --- Segment display (ADR-0034) ------------------------------------------------------------------------------------
	public static final dev.hemicraft.redstone.lamp.SegmentDisplayBlock SEGMENT_DISPLAY = Reg.block("segment_display",
		dev.hemicraft.redstone.lamp.SegmentDisplayBlock::new,
		BlockBehaviour.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.STONE).strength(0.5F).sound(BlockSoundSets.STONE)
			.lightLevel(state -> state.getValue(dev.hemicraft.redstone.lamp.SegmentDisplayBlock.VALUE) > 0 ? 4 : 0),
		"Segment Display", Reg.BlockModel.CUSTOM, Tab.REDSTONE);

	// --- Wires -------------------------------------------------------------------------------------------------------
	public static final PartType RED_ALLOY_WIRE = wire("red_alloy_wire", WireKind.RED_ALLOY, null,
		"Red Alloy Wire");
	public static final Map<DyeColor, PartType> INSULATED_WIRES = new EnumMap<>(DyeColor.class);
	public static final PartType BUNDLED_CABLE = wire("bundled_cable", WireKind.BUNDLED, null,
		"Bundled Cable");
	public static final Map<DyeColor, PartType> BUNDLED_CABLES = new EnumMap<>(DyeColor.class);

	static {
		for (DyeColor color : DyeColor.values()) {
			String en = english(color);
			INSULATED_WIRES.put(color, wire(color.getName() + "_insulated_wire", WireKind.INSULATED, color,
				en + " Insulated Wire"));
			BUNDLED_CABLES.put(color, wire(color.getName() + "_bundled_cable", WireKind.BUNDLED, color,
				en + " Bundled Cable"));
		}
	}

	// --- Gates, tools, lamps -------------------------------------------------------------------------------------------
	public static final Item CIRCUIT_PLATE = Reg.item("circuit_plate", "Circuit Plate",
		Reg.ItemModel.FLAT, Tab.REDSTONE);
	public static final Map<GateKind, PartType> GATES = new EnumMap<>(GateKind.class);
	public static final Item SCREWDRIVER = Reg.item("screwdriver", properties -> new LegacyItem(properties, "item.hemicraft.wrench"), new Item.Properties().stacksTo(1),
		"Screwdriver", Reg.ItemModel.HANDHELD, Tab.REDSTONE);
	public static final Item MULTIMETER = Reg.item("multimeter", MultimeterItem::new, new Item.Properties().stacksTo(1),
		"Multimeter", Reg.ItemModel.FLAT, Tab.REDSTONE);
	public static final Map<DyeColor, LampBlock> LAMPS = new EnumMap<>(DyeColor.class);
	public static final Map<DyeColor, LampBlock> INVERTED_LAMPS = new EnumMap<>(DyeColor.class);
	/** Light fixtures and cage lamps (ADR-0033), by shape and colour; inverted ones light without a signal. */
	public static final Map<LightFixtureBlock.Kind, Map<DyeColor, LightFixtureBlock>> FIXTURES = new EnumMap<>(LightFixtureBlock.Kind.class);
	public static final Map<LightFixtureBlock.Kind, Map<DyeColor, LightFixtureBlock>> INVERTED_FIXTURES =
		new EnumMap<>(LightFixtureBlock.Kind.class);

	static {
		for (GateKind kind : GateKind.values()) {
			PartType type = PartType.face(kind.id() + "_gate", t -> new GatePart(t, kind));
			item(type, kind.english());
			GATES.put(kind, type);
		}
		for (DyeColor color : DyeColor.values()) {
			String en = english(color);
			LAMPS.put(color, lamp(color.getName() + "_lamp", color, false, en + " Lamp"));
			INVERTED_LAMPS.put(color, lamp(color.getName() + "_inverted_lamp", color, true,
				en + " Inverted Lamp"));
		}
		for (LightFixtureBlock.Kind kind : LightFixtureBlock.Kind.values()) {
			Map<DyeColor, LightFixtureBlock> normal = new EnumMap<>(DyeColor.class);
			Map<DyeColor, LightFixtureBlock> inverted = new EnumMap<>(DyeColor.class);
			String enKind = kind == LightFixtureBlock.Kind.FIXTURE ? "Fixture" : "Cage Lamp";
			for (DyeColor color : DyeColor.values()) {
				String en = english(color);
				normal.put(color, fixture(color, false, kind, en + " " + enKind));
				inverted.put(color, fixture(color, true, kind, en + " Inverted " + enKind));
			}
			FIXTURES.put(kind, normal);
			INVERTED_FIXTURES.put(kind, inverted);
		}
	}

	private RedstoneContent() {
	}

	private static LampBlock lamp(String id, DyeColor color, boolean inverted, String names) {
		return Reg.block(id, properties -> new LampBlock(color, inverted, properties),
			BlockBehaviour.Properties.of().strength(0.3F).sound(BlockSoundSets.GLASS)
				.lightLevel(state -> state.getValue(LampBlock.LIT) ? 15 : 0),
			names, Reg.BlockModel.CUSTOM, inverted ? null : Tab.REDSTONE, net.minecraft.world.item.BlockItem::new);
	}

	private static LightFixtureBlock fixture(DyeColor color, boolean inverted, LightFixtureBlock.Kind kind, String names) {
		String id = color.getName() + (inverted ? "_inverted_" : "_") + kind.id();
		return Reg.block(id, properties -> new LightFixtureBlock(color, inverted, kind, properties),
			BlockBehaviour.Properties.of().strength(0.3F).sound(BlockSoundSets.GLASS).noOcclusion()
				.lightLevel(state -> state.getValue(LampBlock.LIT) ? 15 : 0),
			names, Reg.BlockModel.CUSTOM, inverted ? null : Tab.REDSTONE, net.minecraft.world.item.BlockItem::new);
	}

	private static PartType wire(String id, WireKind kind, @Nullable DyeColor color, String names) {
		PartType type = PartType.face(id, t -> new WirePart(t, kind, color));
		item(type, names);
		return type;
	}

	private static Item item(PartType type, String names) {
		return Reg.item(type.id(), properties -> new PartItem(type, properties), new Item.Properties(), names, Reg.ItemModel.FLAT, Tab.REDSTONE);
	}

	public static void init() {
		PartBreaking.init();
		BundledApi.READER.registerForBlockEntity((host, face) -> channel -> {
			int best = 0;
			for (int slot = 0; slot < PartHostBlockEntity.CENTRE; slot++) {
				boolean touches = slot == face.ordinal() || Direction.values()[slot].getAxis() != face.getAxis();
				if (touches && host.part(slot) instanceof WirePart cable && cable.kind() == WireKind.BUNDLED) {
					best = Math.max(best, cable.channel(channel));
				}
			}
			return best;
		}, PART_HOST_ENTITY);
	}

	private static String english(DyeColor color) {
		StringBuilder name = new StringBuilder();
		for (String word : color.getName().split("_")) {
			name.append(name.isEmpty() ? "" : " ").append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
		}
		return name.toString();
	}

}

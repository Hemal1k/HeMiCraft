package dev.hemicraft.processing;

import static dev.hemicraft.machine.MachineLayout.at;
import static dev.hemicraft.machine.MachineLayout.slot;

import dev.hemicraft.HeMiCraft;
import dev.hemicraft.core.registry.Reg;
import dev.hemicraft.core.registry.Tab;
import dev.hemicraft.machine.HorizontalMachineBlock;
import dev.hemicraft.machine.MachineLayout;
import dev.hemicraft.machine.MachineLayout.Info;
import dev.hemicraft.machine.MachineLayout.SlotKind;
import dev.hemicraft.machine.MachineMenu;
import dev.hemicraft.machine.Machines;
import dev.hemicraft.machine.SettingsCardItem;
import dev.hemicraft.machine.UpgradeItem;
import dev.hemicraft.machine.recipe.MachineRecipeKind;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/** Phase 5 content: IC2 processing machines, upgrades and machine components (docs/design/content-list.md, "Machines"). */
public final class ProcessingContent {
	// --- Slots and screen layouts -------------------------------------------------------------------------------
	public static final int INPUT_SLOT = 0;
	public static final int DISCHARGE_SLOT = 1;
	public static final int OUTPUT_SLOT = 2;
	public static final int[] INPUT_SLOTS = {INPUT_SLOT};
	/** Single-input machines: input, battery, output, secondary output, four upgrades. */
	public static final int[] UPGRADE_SLOTS = {4, 5, 6, 7};
	/** Recycler: input, battery, output, four upgrades. */
	public static final int[] RECYCLER_UPGRADE_SLOTS = {3, 4, 5, 6};
	/** Induction furnace: two inputs, battery, two outputs, four upgrades. */
	public static final int[] INDUCTION_INPUT_SLOTS = {0, 1};
	public static final int INDUCTION_DISCHARGE_SLOT = 2;
	public static final int INDUCTION_OUTPUT_SLOT = 3;
	public static final int[] INDUCTION_UPGRADE_SLOTS = {5, 6, 7, 8};

	private static final List<MachineLayout.SlotSpec> UPGRADES = MachineLayout.UPGRADES;

	public static final MachineLayout LAYOUT = layout(at(58, 35), slot(34, 17, SlotKind.INPUT), slot(34, 53, SlotKind.DISCHARGE),
		slot(86, 35, SlotKind.OUTPUT), slot(104, 35, SlotKind.OUTPUT));
	public static final MachineLayout RECYCLER_LAYOUT = layout(at(58, 35), slot(34, 17, SlotKind.INPUT), slot(34, 53, SlotKind.DISCHARGE),
		slot(86, 35, SlotKind.OUTPUT));
	public static final MachineLayout INDUCTION_LAYOUT = layout(at(70, 35), slot(30, 17, SlotKind.INPUT), slot(48, 17, SlotKind.INPUT),
		slot(39, 53, SlotKind.DISCHARGE), slot(96, 35, SlotKind.OUTPUT), slot(114, 35, SlotKind.OUTPUT));

	public static final MenuType<MachineMenu> MENU = Machines.menu("processing_machine", LAYOUT);
	public static final MenuType<MachineMenu> RECYCLER_MENU = Machines.menu("recycler", RECYCLER_LAYOUT);
	public static final MenuType<MachineMenu> INDUCTION_MENU = Machines.menu("induction_furnace", INDUCTION_LAYOUT);
	/** Canning machine (ADR-0035): food, empty cans, battery, output, four upgrades. */
	public static final MachineLayout CANNING_LAYOUT = layout(at(70, 35), slot(30, 17, SlotKind.INPUT), slot(48, 17, SlotKind.INPUT),
		slot(39, 53, SlotKind.DISCHARGE), slot(100, 35, SlotKind.OUTPUT));
	public static final MenuType<MachineMenu> CANNING_MENU = Machines.menu("canning_machine", CANNING_LAYOUT);

	public static final TagKey<Item> RECYCLER_BLACKLIST = TagKey.create(Registries.ITEM, HeMiCraft.id("recycler_blacklist"));
	/** Food the canning machine refuses (harmful or magical food whose effects would be lost). */
	public static final TagKey<Item> CANNING_BLACKLIST = TagKey.create(Registries.ITEM, HeMiCraft.id("canning_blacklist"));

	// --- Components ---------------------------------------------------------------------------------------------
	public static final Item ELECTRONIC_CIRCUIT = component("electronic_circuit", "Electronic Circuit");
	public static final Item ADVANCED_CIRCUIT = component("advanced_circuit", "Advanced Circuit");
	public static final Item SCRAP = component("scrap", "Scrap");
	// Phase 9 crafting components (ADR-0021): alloy and carbon gate the advanced casing, iridium the top tier.
	public static final Item MIXED_METAL_INGOT = component("mixed_metal_ingot", "Mixed Metal Ingot");
	public static final Item ADVANCED_ALLOY = component("advanced_alloy", "Advanced Alloy");
	public static final Item RAW_CARBON_FIBRE = component("raw_carbon_fibre", "Raw Carbon Fibre");
	public static final Item RAW_CARBON_MESH = component("raw_carbon_mesh", "Raw Carbon Mesh");
	public static final Item CARBON_PLATE = component("carbon_plate", "Carbon Plate");
	public static final Item IRIDIUM_ORE = component("iridium_ore", "Iridium Ore");
	public static final Item IRIDIUM_PLATE = component("iridium_plate", "Iridium Reinforced Plate");
	public static final Item SCRAP_BOX = Reg.item("scrap_box", ScrapBoxItem::new, new Item.Properties(),
		"Scrap Box", Reg.ItemModel.FLAT, Tab.MACHINES);
	// Canning (ADR-0035): a filled can restores one shank and gives the empty can back.
	public static final Item TIN_CAN = component("tin_can", "Tin Can");
	public static final Item FILLED_TIN_CAN = Reg.item("filled_tin_can", Item::new, new Item.Properties()
			.food(new FoodProperties(2, 0.6F, false), Consumables.defaultFood().consumeSeconds(0.8F).build()).usingConvertsTo(TIN_CAN),
		"Filled Tin Can", Reg.ItemModel.FLAT, Tab.MACHINES);
	public static final Block MACHINE_CASING = Reg.block("machine_casing", Block::new, Machines.properties(),
		"Machine Casing", Reg.BlockModel.CUBE, Tab.MACHINES);
	public static final Block ADVANCED_MACHINE_CASING = Reg.block("advanced_machine_casing", Block::new, Machines.properties(),
		"Advanced Machine Casing", Reg.BlockModel.CUBE, Tab.MACHINES);

	// --- Upgrades -----------------------------------------------------------------------------------------------
	public static final Map<UpgradeItem.Type, UpgradeItem> UPGRADE_ITEMS = new EnumMap<>(UpgradeItem.Type.class);

	static {
		upgrade(UpgradeItem.Type.OVERCLOCKER, "overclocker_upgrade", "Overclocker Upgrade");
		upgrade(UpgradeItem.Type.TRANSFORMER, "transformer_upgrade", "Transformer Upgrade");
		upgrade(UpgradeItem.Type.ENERGY_STORAGE, "energy_storage_upgrade", "Energy Storage Upgrade");
		upgrade(UpgradeItem.Type.EJECTOR, "ejector_upgrade", "Ejector Upgrade");
		upgrade(UpgradeItem.Type.PULLING, "pulling_upgrade", "Pulling Upgrade");
	}

	public static final Item SETTINGS_CARD = Reg.item("settings_card", SettingsCardItem::new, new Item.Properties().stacksTo(1), "Settings Card",
		Reg.ItemModel.FLAT, Tab.TOOLS);

	// --- Machines -----------------------------------------------------------------------------------------------
	public static final Map<MachineRecipeKind, Machines.Entry<RecipeMachineBlockEntity>> RECIPE_MACHINES = new EnumMap<>(MachineRecipeKind.class);

	static {
		recipeMachine(MachineRecipeKind.MACERATING, "macerator", "Macerator");
		recipeMachine(MachineRecipeKind.EXTRACTING, "extractor", "Extractor");
		recipeMachine(MachineRecipeKind.COMPRESSING, "compressor", "Compressor");
	}

	public static final Machines.Entry<OreWashingPlantBlockEntity> ORE_WASHING_PLANT = Machines.register("ore_washing_plant", "Ore Washing Plant",
		HorizontalMachineBlock::new, OreWashingPlantBlockEntity::new, Machines.properties(), Tab.MACHINES, null);
	public static final Machines.Entry<ThermalCentrifugeBlockEntity> THERMAL_CENTRIFUGE = Machines.register("thermal_centrifuge", "Thermal Centrifuge",
		HorizontalMachineBlock::new, ThermalCentrifugeBlockEntity::new, Machines.properties(), Tab.MACHINES, null);

	static {
		RECIPE_MACHINES.put(MachineRecipeKind.ORE_WASHING, widen(ORE_WASHING_PLANT));
		RECIPE_MACHINES.put(MachineRecipeKind.THERMAL_CENTRIFUGING, widen(THERMAL_CENTRIFUGE));
	}

	@SuppressWarnings("unchecked")
	private static Machines.Entry<RecipeMachineBlockEntity> widen(Machines.Entry<? extends RecipeMachineBlockEntity> entry) {
		return (Machines.Entry<RecipeMachineBlockEntity>) entry;
	}

	// Coal to diamond (ADR-0069): coal dust and flint into a ball, compressed, eight of them round obsidian, compressed again.
	public static final Item COAL_BALL = component("coal_ball", "Coal Ball");
	public static final Item COMPRESSED_COAL_BALL = component("compressed_coal_ball", "Compressed Coal Ball");
	public static final Item COAL_CHUNK = component("coal_chunk", "Coal Chunk");

	public static final Machines.Entry<ElectricFurnaceBlockEntity> ELECTRIC_FURNACE = Machines.register("electric_furnace",
		"Electric Furnace", HorizontalMachineBlock::new, ElectricFurnaceBlockEntity::new, Machines.properties(),
		Tab.MACHINES, null);
	public static final Machines.Entry<RecyclerBlockEntity> RECYCLER = Machines.register("recycler", "Recycler",
		HorizontalMachineBlock::new, RecyclerBlockEntity::new, Machines.properties(), Tab.MACHINES, null);
	public static final Machines.Entry<InductionFurnaceBlockEntity> INDUCTION_FURNACE = Machines.register("induction_furnace",
		"Induction Furnace", HorizontalMachineBlock::new, InductionFurnaceBlockEntity::new, Machines.properties(),
		Tab.MACHINES, null);
	public static final Machines.Entry<CanningMachineBlockEntity> CANNING_MACHINE = Machines.register("canning_machine",
		"Canning Machine", HorizontalMachineBlock::new, CanningMachineBlockEntity::new, Machines.properties(),
		Tab.MACHINES, null);

	private ProcessingContent() {
	}

	public static Machines.Entry<RecipeMachineBlockEntity> macerator() {
		return RECIPE_MACHINES.get(MachineRecipeKind.MACERATING);
	}

	public static Machines.Entry<RecipeMachineBlockEntity> extractor() {
		return RECIPE_MACHINES.get(MachineRecipeKind.EXTRACTING);
	}

	public static Machines.Entry<RecipeMachineBlockEntity> compressor() {
		return RECIPE_MACHINES.get(MachineRecipeKind.COMPRESSING);
	}

	public static UpgradeItem upgrade(UpgradeItem.Type type) {
		return UPGRADE_ITEMS.get(type);
	}

	/** All processing machine blocks, for datagen and tags. */
	public static List<Block> machineBlocks() {
		List<Block> blocks = new ArrayList<>();
		RECIPE_MACHINES.values().forEach(entry -> blocks.add(entry.block()));
		blocks.add(ELECTRIC_FURNACE.block());
		blocks.add(RECYCLER.block());
		blocks.add(INDUCTION_FURNACE.block());
		blocks.add(CANNING_MACHINE.block());
		return blocks;
	}

	private static MachineLayout layout(MachineLayout.Point progress, MachineLayout.SlotSpec... slots) {
		List<MachineLayout.SlotSpec> all = new ArrayList<>(List.of(slots));
		all.addAll(UPGRADES);
		return new MachineLayout(List.copyOf(all), at(8, 17), progress, null, Info.CONSUMPTION, MachineLayout.BUTTON);
	}

	private static Item component(String name, String english) {
		return Reg.item(name, english, Reg.ItemModel.FLAT, Tab.MACHINES);
	}

	private static void upgrade(UpgradeItem.Type type, String name, String english) {
		UPGRADE_ITEMS.put(type, Reg.item(name, p -> new UpgradeItem(type, p), new Item.Properties(), english,
			Reg.ItemModel.FLAT, Tab.MACHINES));
	}

	private static void recipeMachine(MachineRecipeKind kind, String name, String names) {
		RECIPE_MACHINES.put(kind, Machines.register(name, names, HorizontalMachineBlock::new,
			(type, pos, state) -> new RecipeMachineBlockEntity(type, kind, pos, state), Machines.properties(), Tab.MACHINES, null));
	}

	public static void init() {
		MachineRecipeKind.init();
		net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage.SIDED.registerForBlockEntity((plant, side) -> plant.tank, ORE_WASHING_PLANT.type());
	}
}

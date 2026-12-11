package dev.hemicraft.energy;

import dev.hemicraft.energy.pad.ChargePadBlockEntity;
import dev.hemicraft.energy.pad.ChargePadBlock;
import dev.hemicraft.energy.cable.SwitchedCableBlock;
import net.minecraft.server.level.ServerLevel;
import dev.hemicraft.api.redstone.BundledApi;
import dev.hemicraft.energy.cable.ControlNets;
import dev.hemicraft.HeMiCraft;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.Block;
import java.util.Set;
import dev.hemicraft.api.energy.EnergyApi;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Registry;
import dev.hemicraft.energy.monitor.EnergyMonitorMenu;
import dev.hemicraft.energy.monitor.EnergyMonitorBlockEntity;
import dev.hemicraft.energy.monitor.EnergyMonitorBlock;
import static dev.hemicraft.machine.MachineLayout.at;
import static dev.hemicraft.machine.MachineLayout.slot;

import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.core.registry.Reg;
import dev.hemicraft.core.registry.Tab;
import dev.hemicraft.energy.cable.CableBlock;
import dev.hemicraft.energy.cable.CableType;
import dev.hemicraft.energy.generator.CreativeGeneratorBlock;
import dev.hemicraft.energy.generator.CreativeGeneratorBlockEntity;
import dev.hemicraft.energy.generator.GeneratorBlockEntity;
import dev.hemicraft.energy.generator.GeothermalGeneratorBlockEntity;
import dev.hemicraft.energy.generator.PassiveGeneratorBlockEntity;
import dev.hemicraft.energy.item.BatteryItem;
import dev.hemicraft.energy.item.EnergyBlockItem;
import dev.hemicraft.energy.net.EnergyNets;
import dev.hemicraft.energy.storage.StorageBlockEntity;
import dev.hemicraft.energy.storage.StorageTier;
import dev.hemicraft.energy.transformer.TransformerBlockEntity;
import dev.hemicraft.machine.DirectionalMachineBlock;
import dev.hemicraft.machine.HorizontalMachineBlock;
import dev.hemicraft.machine.MachineBlock;
import dev.hemicraft.machine.MachineLayout;
import dev.hemicraft.machine.MachineLayout.Info;
import dev.hemicraft.machine.MachineLayout.SlotKind;
import dev.hemicraft.machine.MachineMenu;
import dev.hemicraft.machine.Machines;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import team.reborn.energy.api.EnergyStorage;

/** Phase 4 content: cables, storage, transformers, generators and batteries (docs/design/content-list.md, "Energy"). */
public final class EnergyContent {
	// --- Screen layouts ---------------------------------------------------------------------------------------------
	public static final MachineLayout STORAGE_LAYOUT = new MachineLayout(
		List.of(slot(56, 17, SlotKind.CHARGE), slot(56, 53, SlotKind.DISCHARGE)), at(82, 17), null, null, Info.NONE);
	public static final MachineLayout TRANSFORMER_LAYOUT = new MachineLayout(List.of(), at(82, 17), null, null, Info.TRANSFORMER);
	public static final MachineLayout GENERATOR_LAYOUT = new MachineLayout(
		List.of(slot(56, 53, SlotKind.FUEL), slot(116, 35, SlotKind.CHARGE)), at(82, 17), null, at(57, 36), Info.GENERATION);
	public static final MachineLayout GEOTHERMAL_LAYOUT = new MachineLayout(
		List.of(slot(56, 17, SlotKind.INPUT), slot(56, 53, SlotKind.OUTPUT), slot(116, 35, SlotKind.CHARGE)), at(82, 17), null, at(57, 36),
		Info.GENERATION);
	public static final MachineLayout PASSIVE_LAYOUT = new MachineLayout(List.of(slot(116, 35, SlotKind.CHARGE)), at(82, 17), null, null,
		Info.GENERATION);

	public static final MenuType<MachineMenu> STORAGE_MENU = Machines.menu("energy_storage", STORAGE_LAYOUT);
	public static final MenuType<MachineMenu> TRANSFORMER_MENU = Machines.menu("transformer", TRANSFORMER_LAYOUT);
	public static final MenuType<MachineMenu> GENERATOR_MENU = Machines.menu("generator", GENERATOR_LAYOUT);
	public static final MenuType<MachineMenu> GEOTHERMAL_MENU = Machines.menu("geothermal_generator", GEOTHERMAL_LAYOUT);
	public static final MenuType<MachineMenu> PASSIVE_MENU = Machines.menu("passive_generator", PASSIVE_LAYOUT);

	// --- Cables -------------------------------------------------------------------------------------------------
	public static final Map<CableType, CableBlock> CABLES = new EnumMap<>(CableType.class);

	static {
		for (CableType type : CableType.values()) {
			BlockBehaviour.Properties properties = BlockBehaviour.Properties.of().mapColor(MapColor.WOOL).strength(0.2F)
				.sound(BlockSoundSets.WOOL).noOcclusion().pushReaction(PushReaction.POPPED);
			CABLES.put(type, Reg.block(type.id(), p -> new CableBlock(type, p), properties, type.names(), Reg.BlockModel.CUSTOM, Tab.ENERGY));
		}
	}

	/** Detector and splitter cables (ADR-0069). */
	public static final SwitchedCableBlock DETECTOR_CABLE = Reg.block("detector_cable", p -> new SwitchedCableBlock(SwitchedCableBlock.Kind.DETECTOR, p),
		switchedCable(), "Detector Cable", Reg.BlockModel.CUSTOM, Tab.ENERGY);
	public static final SwitchedCableBlock SPLITTER_CABLE = Reg.block("splitter_cable", p -> new SwitchedCableBlock(SwitchedCableBlock.Kind.SPLITTER, p),
		switchedCable(), "Splitter Cable", Reg.BlockModel.CUSTOM, Tab.ENERGY);

	private static BlockBehaviour.Properties switchedCable() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(1.5F).sound(BlockSoundSets.METAL).requiresCorrectToolForDrops();
	}

	/** Charge pad (ADR-0069). */
	public static final ChargePadBlock CHARGE_PAD = Reg.block("charge_pad", ChargePadBlock::new, Machines.properties(), "Charge Pad",
		Reg.BlockModel.CUSTOM, Tab.ENERGY);
	public static final BlockEntityType<ChargePadBlockEntity> CHARGE_PAD_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
		HeMiCraft.id("charge_pad"), new BlockEntityType<>(ChargePadBlockEntity::new, Set.<Block>of(CHARGE_PAD)));

	// --- Generators ---------------------------------------------------------------------------------------------
	public static final Machines.Entry<GeneratorBlockEntity> GENERATOR = Machines.register("generator",
		"Generator", HorizontalMachineBlock::new, GeneratorBlockEntity::new, Machines.properties(), Tab.ENERGY, null);
	public static final Machines.Entry<GeothermalGeneratorBlockEntity> GEOTHERMAL_GENERATOR = Machines.register("geothermal_generator",
		"Geothermal Generator", HorizontalMachineBlock::new, GeothermalGeneratorBlockEntity::new,
		Machines.properties(), Tab.ENERGY, null);
	public static final Machines.Entry<PassiveGeneratorBlockEntity> SOLAR_PANEL = passive("solar_panel",
		"Solar Panel", PassiveGeneratorBlockEntity.Kind.SOLAR);
	public static final Machines.Entry<PassiveGeneratorBlockEntity> WATER_MILL = passive("water_mill",
		"Water Mill", PassiveGeneratorBlockEntity.Kind.WATER);
	public static final Machines.Entry<PassiveGeneratorBlockEntity> WIND_MILL = passive("wind_mill",
		"Wind Mill", PassiveGeneratorBlockEntity.Kind.WIND);
	public static final Machines.Entry<CreativeGeneratorBlockEntity> CREATIVE_GENERATOR = Machines.register("creative_generator",
		"Creative Generator", CreativeGeneratorBlock::new, CreativeGeneratorBlockEntity::new,
		Machines.properties().strength(-1.0F, 3_600_000.0F).noLootTable(), Tab.ENERGY, null);

	// --- Storage and transformers -------------------------------------------------------------------------------
	public static final Map<StorageTier, Machines.Entry<StorageBlockEntity>> STORAGE = new EnumMap<>(StorageTier.class);
	public static final Map<EnergyTier, Machines.Entry<TransformerBlockEntity>> TRANSFORMERS = new EnumMap<>(EnergyTier.class);

	static {
		for (StorageTier tier : StorageTier.values()) {
			STORAGE.put(tier, Machines.register(tier.id(), tier.names(), DirectionalMachineBlock::new,
				(type, pos, state) -> new StorageBlockEntity(type, tier, pos, state), Machines.properties(), Tab.ENERGY,
				(block, properties) -> new EnergyBlockItem(block, properties.stacksTo(1), tier.capacity())));
		}
		for (EnergyTier low : List.of(EnergyTier.LV, EnergyTier.MV, EnergyTier.HV, EnergyTier.EV)) {
			String id = low.name().toLowerCase(java.util.Locale.ROOT) + "_transformer";
			TRANSFORMERS.put(low, Machines.register(id, low.name() + " Transformer",
				DirectionalMachineBlock::new, (type, pos, state) -> new TransformerBlockEntity(type, low, pos, state),
				Machines.properties(), Tab.ENERGY, null));
		}
	}

	// --- Batteries ----------------------------------------------------------------------------------------------
	public static final BatteryItem RE_BATTERY = battery("re_battery", "RE-Battery", EnergyTier.LV, 10_000);
	public static final BatteryItem ADVANCED_RE_BATTERY = battery("advanced_re_battery",
		"Advanced RE-Battery", EnergyTier.MV, 100_000);
	public static final BatteryItem ENERGY_CRYSTAL = battery("energy_crystal", "Energy Crystal",
		EnergyTier.HV, 1_000_000);
	public static final BatteryItem LAPOTRON_CRYSTAL = battery("lapotron_crystal", "Lapotron Crystal",
		EnergyTier.EV, 10_000_000);
	public static final List<BatteryItem> BATTERIES = List.of(RE_BATTERY, ADVANCED_RE_BATTERY, ENERGY_CRYSTAL, LAPOTRON_CRYSTAL);

	private EnergyContent() {
	}

	private static Machines.Entry<PassiveGeneratorBlockEntity> passive(String name, String names, PassiveGeneratorBlockEntity.Kind kind) {
		return Machines.register(name, names, MachineBlock::new, (type, pos, state) -> new PassiveGeneratorBlockEntity(type, kind, pos, state),
			Machines.properties(), Tab.ENERGY, null);
	}

	private static BatteryItem battery(String name, String names, EnergyTier tier, long capacity) {
		BatteryItem item = Reg.item(name, p -> new BatteryItem(tier, capacity, p), new Item.Properties(), names, Reg.ItemModel.FLAT, Tab.ENERGY);
		EnergyStorage.ITEM.registerForItems((stack, context) -> team.reborn.energy.api.base.SimpleEnergyItem.createStorage(context, capacity,
			tier.packet(), tier.packet()), item);
		return item;
	}

	public static final EnergyMonitorBlock ENERGY_MONITOR = Reg.block("energy_monitor", EnergyMonitorBlock::new, Machines.properties(),
		"Energy Monitor", Reg.BlockModel.CUSTOM, Tab.ENERGY);
	public static final BlockEntityType<EnergyMonitorBlockEntity> ENERGY_MONITOR_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
		HeMiCraft.id("energy_monitor"), new BlockEntityType<>(EnergyMonitorBlockEntity::new, Set.<Block>of(ENERGY_MONITOR)));
	public static final MenuType<EnergyMonitorMenu> ENERGY_MONITOR_MENU = Registry.register(BuiltInRegistries.MENU, HeMiCraft.id("energy_monitor"),
		new MenuType<>(EnergyMonitorMenu::new, FeatureFlags.VANILLA_SET));

	public static void init() {
		EnergyMonitorMenu.init();
		FluidStorage.SIDED.registerForBlockEntity((generator, side) -> generator.tank, GEOTHERMAL_GENERATOR.type());
		EnergyNets.init();
		EnergyApi.SINK.registerForBlockEntity((pad, side) -> pad.energy().sink, CHARGE_PAD_ENTITY);
		ControlNets.init();
		BundledApi.READER.registerForBlocks((level, pos, state, entity, face) -> state.getValue(CableBlock.CORE) && level instanceof ServerLevel server
			? channel -> ControlNets.get(server).signal(pos, channel) : null, CABLES.values().toArray(Block[]::new));
	}
}

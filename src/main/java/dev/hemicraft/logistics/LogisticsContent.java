package dev.hemicraft.logistics;

import dev.hemicraft.logistics.farm.FarmingMachineBlockEntity;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import dev.hemicraft.logistics.crafting.AutoCrafterBlockEntity;
import dev.hemicraft.logistics.quarry.FrameBlock;
import dev.hemicraft.logistics.quarry.LandmarkBlock;
import dev.hemicraft.logistics.quarry.MiningPipeBlock;
import dev.hemicraft.logistics.quarry.MiningWellBlockEntity;
import dev.hemicraft.logistics.quarry.QuarryBlockEntity;

import dev.hemicraft.HeMiCraft;
import dev.hemicraft.api.energy.EnergyApi;
import dev.hemicraft.core.registry.Reg;
import dev.hemicraft.core.registry.Tab;
import dev.hemicraft.logistics.engine.CombustionEngineBlockEntity;
import dev.hemicraft.logistics.engine.EngineBlock;
import dev.hemicraft.logistics.engine.RedstoneEngineBlockEntity;
import dev.hemicraft.logistics.fluid.FloodGateBlockEntity;
import dev.hemicraft.machine.MachineLayout;
import dev.hemicraft.machine.MachineLayout.Info;
import dev.hemicraft.machine.MachineLayout.SlotKind;
import dev.hemicraft.machine.MachineMenu;
import dev.hemicraft.machine.Machines;
import java.util.List;
import net.minecraft.world.inventory.MenuType;
import dev.hemicraft.logistics.fluid.FluidDeviceBlock;
import dev.hemicraft.logistics.fluid.PumpBlockEntity;
import dev.hemicraft.logistics.fluid.TankBlockEntity;
import dev.hemicraft.logistics.storage.BulkCrateBlock;
import dev.hemicraft.logistics.storage.BulkCrateBlockEntity;
import dev.hemicraft.logistics.pipe.FacadeItem;
import dev.hemicraft.logistics.pipe.FacadeRecipe;
import dev.hemicraft.logistics.pipe.FluidPipeBlock;
import dev.hemicraft.logistics.pipe.PaintbrushItem;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeSerializer;
import dev.hemicraft.logistics.pipe.FluidPipeBlockEntity;
import dev.hemicraft.logistics.pipe.ItemPipeBlock;
import dev.hemicraft.logistics.pipe.PipeBlockEntity;
import dev.hemicraft.logistics.pipe.PipeType;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.entity.BlockEntity;
import team.reborn.energy.api.EnergyStorage;

/** Phase 6 content: BuildCraft-style logistics (docs/design/content-list.md, "Logistics"). */
public final class LogisticsContent {
	private static BlockEntityType<PipeBlockEntity> pipeType;
	private static BlockEntityType<FluidPipeBlockEntity> fluidPipeType;
	private static BlockEntityType<TankBlockEntity> tankType;
	private static BlockEntityType<PumpBlockEntity> pumpType;
	private static BlockEntityType<FloodGateBlockEntity> floodGateType;

	public static final Map<PipeType, ItemPipeBlock> ITEM_PIPES = new EnumMap<>(PipeType.class);
	public static final Map<PipeType, FluidPipeBlock> FLUID_PIPES = new EnumMap<>(PipeType.class);

	static {
		for (PipeType type : PipeType.values()) {
			BlockBehaviour.Properties properties = BlockBehaviour.Properties.of().mapColor(mapColor(type)).strength(0.25F)
				.sound(type == PipeType.WOODEN ? BlockSoundSets.WOOD : BlockSoundSets.STONE).noOcclusion().dynamicShape();
			ITEM_PIPES.put(type, Reg.block(type.id(), p -> new ItemPipeBlock(type, () -> pipeType, p), properties, type.names(),
				Reg.BlockModel.CUSTOM, Tab.LOGISTICS));
		}
		for (PipeType type : PipeType.values()) {
			if (type.fluidRate() > 0) {
				BlockBehaviour.Properties properties = BlockBehaviour.Properties.of().mapColor(mapColor(type)).strength(0.25F)
					.sound(type == PipeType.WOODEN ? BlockSoundSets.WOOD : BlockSoundSets.STONE).noOcclusion().dynamicShape();
				FLUID_PIPES.put(type, Reg.block(type.fluidId(), p -> new FluidPipeBlock(type, () -> fluidPipeType, p), properties,
					type.fluidNames(), Reg.BlockModel.CUSTOM, Tab.LOGISTICS));
			}
		}
	}

	public static final FluidDeviceBlock TANK = Reg.block("tank",
		p -> new FluidDeviceBlock(() -> tankType, (pos, state) -> new TankBlockEntity(tankType, pos, state), Block.box(1, 0, 1, 15, 16, 15), p),
		BlockBehaviour.Properties.of().mapColor(MapColor.NONE).strength(0.5F).sound(BlockSoundSets.GLASS).noOcclusion(),
		"Tank", Reg.BlockModel.CUSTOM, Tab.LOGISTICS);
	public static final FluidDeviceBlock PUMP = Reg.block("pump",
		p -> new FluidDeviceBlock(() -> pumpType, (pos, state) -> new PumpBlockEntity(pumpType, pos, state), p),
		BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0F).sound(BlockSoundSets.METAL).requiresCorrectToolForDrops(),
		"Pump", Reg.BlockModel.CUSTOM, Tab.LOGISTICS);
	public static final FluidDeviceBlock FLOOD_GATE = Reg.block("flood_gate",
		p -> new FluidDeviceBlock(() -> floodGateType, (pos, state) -> new FloodGateBlockEntity(floodGateType, pos, state), p),
		BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0F).sound(BlockSoundSets.METAL).requiresCorrectToolForDrops(),
		"Flood Gate", Reg.BlockModel.CUSTOM, Tab.LOGISTICS);

	public static final BulkCrateBlock BULK_CRATE = Reg.block("bulk_crate", BulkCrateBlock::new,
		BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.5F).sound(BlockSoundSets.WOOD),
		"Bulk Crate", Reg.BlockModel.CUSTOM, Tab.LOGISTICS);
	public static final BlockEntityType<BulkCrateBlockEntity> BULK_CRATE_ENTITY = register("bulk_crate",
		new BlockEntityType<>(BulkCrateBlockEntity::new, Set.<Block>of(BULK_CRATE)));

	public static final BlockEntityType<PipeBlockEntity> ITEM_PIPE = pipeType = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
		HeMiCraft.id("item_pipe"), new BlockEntityType<>((pos, state) -> new PipeBlockEntity(pipeType, pos, state), Set.<Block>copyOf(ITEM_PIPES.values())));

	public static final BlockEntityType<FluidPipeBlockEntity> FLUID_PIPE = fluidPipeType = register("fluid_pipe",
		new BlockEntityType<>((pos, state) -> new FluidPipeBlockEntity(fluidPipeType, pos, state), Set.<Block>copyOf(FLUID_PIPES.values())));
	// --- Facades and paintbrush (ADR-0034) ---
	public static final DataComponentType<Block> FACADE_BLOCK = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
		HeMiCraft.id("facade_block"), DataComponentType.<Block>builder().persistent(BuiltInRegistries.BLOCK.byNameCodec())
			.networkSynchronized(ByteBufCodecs.registry(Registries.BLOCK)).build());
	public static final DataComponentType<DyeColor> PIPE_COLOR = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
		HeMiCraft.id("pipe_color"), DataComponentType.<DyeColor>builder().persistent(DyeColor.CODEC)
			.networkSynchronized(DyeColor.STREAM_CODEC).build());
	public static final FacadeItem FACADE = Reg.item("facade", FacadeItem::new, new Item.Properties(), "Cover Plate",
		Reg.ItemModel.CUSTOM, Tab.LOGISTICS);
	public static final PaintbrushItem PAINTBRUSH = Reg.item("paintbrush", PaintbrushItem::new,
		new Item.Properties().durability(PaintbrushItem.STROKES), "Paintbrush", Reg.ItemModel.CUSTOM, Tab.LOGISTICS);
	public static final RecipeSerializer<FacadeRecipe> FACADE_RECIPE = Registry.register(BuiltInRegistries.RECIPE_SERIALIZER,
		HeMiCraft.id("facade"), FacadeRecipe.SERIALIZER);

	public static final BlockEntityType<TankBlockEntity> TANK_ENTITY = tankType = register("tank",
		new BlockEntityType<>((pos, state) -> new TankBlockEntity(tankType, pos, state), Set.<Block>of(TANK)));
	public static final BlockEntityType<PumpBlockEntity> PUMP_ENTITY = pumpType = register("pump",
		new BlockEntityType<>((pos, state) -> new PumpBlockEntity(pumpType, pos, state), Set.<Block>of(PUMP)));
	public static final BlockEntityType<FloodGateBlockEntity> FLOOD_GATE_ENTITY = floodGateType = register("flood_gate",
		new BlockEntityType<>((pos, state) -> new FloodGateBlockEntity(floodGateType, pos, state), Set.<Block>of(FLOOD_GATE)));

	// --- Engines --------------------------------------------------------------------------------------------------
	public static final MachineLayout REDSTONE_ENGINE_LAYOUT = new MachineLayout(List.of(), MachineLayout.at(82, 17), null, null,
		Info.ENGINE);
	public static final MachineLayout COMBUSTION_ENGINE_LAYOUT = new MachineLayout(
		List.of(MachineLayout.slot(56, 17, SlotKind.INPUT), MachineLayout.slot(56, 53, SlotKind.OUTPUT)), MachineLayout.at(82, 17), null,
		MachineLayout.at(57, 36), Info.ENGINE);
	public static final MenuType<MachineMenu> REDSTONE_ENGINE_MENU = Machines.menu("redstone_engine", REDSTONE_ENGINE_LAYOUT);
	public static final MenuType<MachineMenu> COMBUSTION_ENGINE_MENU = Machines.menu("combustion_engine", COMBUSTION_ENGINE_LAYOUT);

	public static final Machines.Entry<RedstoneEngineBlockEntity> REDSTONE_ENGINE = Machines.register("redstone_engine",
		"Redstone Engine", EngineBlock::new, RedstoneEngineBlockEntity::new, Machines.properties(),
		Tab.LOGISTICS, null);
	public static final Machines.Entry<CombustionEngineBlockEntity> COMBUSTION_ENGINE = Machines.register("combustion_engine",
		"Semifluid Generator", EngineBlock::new, CombustionEngineBlockEntity::new, Machines.properties(),
		Tab.ENERGY, null);

	// --- Refinery -------------------------------------------------------------------------------------------------
	public static final MachineLayout REFINERY_LAYOUT = new MachineLayout(
		MachineLayout.withUpgrades(MachineLayout.slot(36, 17, SlotKind.INPUT), MachineLayout.slot(36, 53, SlotKind.OUTPUT),
			MachineLayout.slot(106, 17, SlotKind.INPUT), MachineLayout.slot(106, 53, SlotKind.OUTPUT)),
		MachineLayout.at(82, 17), null, null, Info.CONSUMPTION);
	public static final MenuType<MachineMenu> REFINERY_MENU = Machines.menu("refinery", REFINERY_LAYOUT);
	public static final Machines.Entry<dev.hemicraft.logistics.oil.RefineryBlockEntity> REFINERY = Machines.register("refinery",
		"Refinery", dev.hemicraft.machine.HorizontalMachineBlock::new,
		dev.hemicraft.logistics.oil.RefineryBlockEntity::new, Machines.properties(), Tab.LOGISTICS, null);

	// --- Quarry, mining well, landmarks ---------------------------------------------------------------------------
	public static final FrameBlock FRAME = Reg.block("frame", FrameBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
		.strength(5.0F, 6.0F).noOcclusion().noLootTable().sound(BlockSoundSets.METAL), "Drilling Frame",
		Reg.BlockModel.CUBE, null, null);
	public static final MiningPipeBlock MINING_PIPE = Reg.block("mining_pipe", MiningPipeBlock::new, BlockBehaviour.Properties.of()
		.mapColor(MapColor.METAL).strength(2.0F, 6.0F).noOcclusion().noLootTable().sound(BlockSoundSets.METAL),
		"Mining Pipe", Reg.BlockModel.CUSTOM, null, null);
	public static final LandmarkBlock LANDMARK = Reg.block("landmark", LandmarkBlock::new, BlockBehaviour.Properties.of()
		.noCollision().instabreak().lightLevel(state -> 7).sound(BlockSoundSets.WOOD).pushReaction(PushReaction.POPPED),
		"Survey Marker", Reg.BlockModel.CUSTOM, Tab.LOGISTICS, BlockItem::new);

	public static final MachineLayout QUARRY_LAYOUT = new MachineLayout(MachineLayout.withUpgrades(
		MachineLayout.slot(62, 17, SlotKind.OUTPUT), MachineLayout.slot(80, 17, SlotKind.OUTPUT), MachineLayout.slot(98, 17, SlotKind.OUTPUT),
		MachineLayout.slot(62, 35, SlotKind.OUTPUT), MachineLayout.slot(80, 35, SlotKind.OUTPUT), MachineLayout.slot(98, 35, SlotKind.OUTPUT),
		MachineLayout.slot(62, 53, SlotKind.OUTPUT), MachineLayout.slot(80, 53, SlotKind.OUTPUT), MachineLayout.slot(98, 53, SlotKind.OUTPUT)),
		MachineLayout.at(26, 17), null, null, Info.CONSUMPTION);
	public static final MachineLayout MINING_WELL_LAYOUT = new MachineLayout(MachineLayout.withUpgrades(
		MachineLayout.slot(71, 26, SlotKind.OUTPUT), MachineLayout.slot(89, 26, SlotKind.OUTPUT),
		MachineLayout.slot(71, 44, SlotKind.OUTPUT), MachineLayout.slot(89, 44, SlotKind.OUTPUT),
		MachineLayout.slot(110, 35, SlotKind.INPUT)),
		MachineLayout.at(26, 17), null, null, Info.CONSUMPTION);
	public static final MenuType<MachineMenu> QUARRY_MENU = Machines.menu("quarry", QUARRY_LAYOUT);
	public static final MenuType<MachineMenu> MINING_WELL_MENU = Machines.menu("mining_well", MINING_WELL_LAYOUT);
	public static final Machines.Entry<QuarryBlockEntity> QUARRY = Machines.register("quarry", "Quarry",
		dev.hemicraft.machine.HorizontalMachineBlock::new, QuarryBlockEntity::new, Machines.properties(), Tab.LOGISTICS, null);
	public static final Machines.Entry<MiningWellBlockEntity> MINING_WELL = Machines.register("mining_well",
		"Mining Well", dev.hemicraft.machine.HorizontalMachineBlock::new, MiningWellBlockEntity::new,
		Machines.properties(), Tab.LOGISTICS, null);

	public static final MachineLayout FILLER_LAYOUT = new MachineLayout(MachineLayout.withUpgrades(
		MachineLayout.slot(62, 17, SlotKind.INPUT), MachineLayout.slot(80, 17, SlotKind.INPUT), MachineLayout.slot(98, 17, SlotKind.INPUT),
		MachineLayout.slot(62, 35, SlotKind.INPUT), MachineLayout.slot(80, 35, SlotKind.INPUT), MachineLayout.slot(98, 35, SlotKind.INPUT),
		MachineLayout.slot(62, 53, SlotKind.INPUT), MachineLayout.slot(80, 53, SlotKind.INPUT), MachineLayout.slot(98, 53, SlotKind.INPUT)),
		MachineLayout.at(26, 17), null, null, Info.FILLER, MachineLayout.BUTTON);
	public static final MenuType<MachineMenu> FILLER_MENU = Machines.menu("filler", FILLER_LAYOUT);
	public static final Machines.Entry<dev.hemicraft.logistics.quarry.FillerBlockEntity> FILLER = Machines.register("filler",
		"Filler", dev.hemicraft.machine.HorizontalMachineBlock::new,
		dev.hemicraft.logistics.quarry.FillerBlockEntity::new, Machines.properties(), Tab.LOGISTICS, null);

	public static final MachineLayout FARMING_MACHINE_LAYOUT = new MachineLayout(MachineLayout.withUpgrades(
		MachineLayout.slot(30, 17, SlotKind.INPUT), MachineLayout.slot(48, 17, SlotKind.INPUT),
		MachineLayout.slot(30, 35, SlotKind.INPUT), MachineLayout.slot(48, 35, SlotKind.INPUT),
		MachineLayout.slot(30, 53, SlotKind.INPUT), MachineLayout.slot(48, 53, SlotKind.INPUT),
		MachineLayout.slot(76, 17, SlotKind.OUTPUT), MachineLayout.slot(94, 17, SlotKind.OUTPUT), MachineLayout.slot(112, 17, SlotKind.OUTPUT),
		MachineLayout.slot(76, 35, SlotKind.OUTPUT), MachineLayout.slot(94, 35, SlotKind.OUTPUT), MachineLayout.slot(112, 35, SlotKind.OUTPUT),
		MachineLayout.slot(76, 53, SlotKind.OUTPUT), MachineLayout.slot(94, 53, SlotKind.OUTPUT), MachineLayout.slot(112, 53, SlotKind.OUTPUT)),
		MachineLayout.at(8, 17), null, null, Info.CONSUMPTION);
	public static final MenuType<MachineMenu> FARMING_MACHINE_MENU = Machines.menu("farming_machine", FARMING_MACHINE_LAYOUT);
	public static final Machines.Entry<FarmingMachineBlockEntity> FARMING_MACHINE = Machines.register("farming_machine",
		"Farming Machine", dev.hemicraft.machine.HorizontalMachineBlock::new, FarmingMachineBlockEntity::new,
		Machines.properties(), Tab.LOGISTICS, null);

	// --- Auto crafter ---------------------------------------------------------------------------------------------
	public static final MachineLayout AUTO_CRAFTER_LAYOUT = new MachineLayout(MachineLayout.withUpgrades(
		MachineLayout.slot(30, 17, SlotKind.INPUT), MachineLayout.slot(48, 17, SlotKind.INPUT), MachineLayout.slot(66, 17, SlotKind.INPUT),
		MachineLayout.slot(30, 35, SlotKind.INPUT), MachineLayout.slot(48, 35, SlotKind.INPUT), MachineLayout.slot(66, 35, SlotKind.INPUT),
		MachineLayout.slot(30, 53, SlotKind.INPUT), MachineLayout.slot(48, 53, SlotKind.INPUT), MachineLayout.slot(66, 53, SlotKind.INPUT),
		MachineLayout.slot(112, 35, SlotKind.OUTPUT)),
		MachineLayout.at(8, 17), MachineLayout.at(86, 35), null, Info.CONSUMPTION);
	public static final MenuType<MachineMenu> AUTO_CRAFTER_MENU = Machines.menu("auto_crafter", AUTO_CRAFTER_LAYOUT);
	public static final Machines.Entry<AutoCrafterBlockEntity> AUTO_CRAFTER = Machines.register("auto_crafter",
		"Auto Crafter", dev.hemicraft.machine.HorizontalMachineBlock::new, AutoCrafterBlockEntity::new,
		Machines.properties(), Tab.LOGISTICS, null);

	private static <T extends BlockEntity> BlockEntityType<T> register(String name, BlockEntityType<T> type) {
		return Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, HeMiCraft.id(name), type);
	}

	private LogisticsContent() {
	}

	private static MapColor mapColor(PipeType type) {
		return switch (type) {
			case WOODEN -> MapColor.WOOD;
			case SANDSTONE -> MapColor.SAND;
			case IRON -> MapColor.METAL;
			case GOLD -> MapColor.GOLD;
			case DIAMOND -> MapColor.DIAMOND;
			case EMERALD -> MapColor.EMERALD;
			case OBSIDIAN, VOID -> MapColor.COLOR_BLACK;
			case CLAY -> MapColor.CLAY;
			default -> MapColor.STONE;
		};
	}

	public static void init() {
		dev.hemicraft.logistics.oil.OilContent.init();
		dev.hemicraft.logistics.pipe.FilterMenu.init();
		ItemStorage.SIDED.registerForBlockEntity(PipeBlockEntity::intake, ITEM_PIPE);
		ItemStorage.SIDED.registerForBlockEntity((crate, side) -> crate.storage, BULK_CRATE_ENTITY);
		EnergyApi.SINK.registerForBlockEntity((pipe, side) -> pipe.energy() == null ? null : pipe.energy().sink, ITEM_PIPE);
		EnergyStorage.SIDED.registerForBlockEntity((pipe, side) -> pipe.energy() == null ? null : pipe.energy().trStorage(true, false),
			ITEM_PIPE);
		EnergyApi.SINK.registerForBlockEntity((pipe, side) -> pipe.energy() == null ? null : pipe.energy().sink, FLUID_PIPE);
		EnergyStorage.SIDED.registerForBlockEntity((pipe, side) -> pipe.energy() == null ? null : pipe.energy().trStorage(true, false),
			FLUID_PIPE);
		EnergyApi.SINK.registerForBlockEntity((pump, side) -> pump.energy().sink, PUMP_ENTITY);
		EnergyStorage.SIDED.registerForBlockEntity((pump, side) -> pump.energy().trStorage(true, false), PUMP_ENTITY);
		FluidStorage.SIDED.registerForBlockEntity(FluidPipeBlockEntity::storage, FLUID_PIPE);
		FluidStorage.SIDED.registerForBlockEntity(TankBlockEntity::storage, TANK_ENTITY);
		FluidStorage.SIDED.registerForBlockEntity(PumpBlockEntity::storage, PUMP_ENTITY);
		FluidStorage.SIDED.registerForBlockEntity(FloodGateBlockEntity::storage, FLOOD_GATE_ENTITY);
		FluidStorage.SIDED.registerForBlockEntity((engine, side) -> engine.storage(), COMBUSTION_ENGINE.type());
		FluidStorage.SIDED.registerForBlockEntity((refinery, side) -> refinery.storage(), REFINERY.type());
	}
}

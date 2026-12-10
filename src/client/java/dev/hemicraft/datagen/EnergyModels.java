package dev.hemicraft.datagen;

import net.minecraft.core.registries.BuiltInRegistries;
import dev.hemicraft.energy.pad.ChargePadBlock;
import dev.hemicraft.energy.cable.SwitchedCableBlock;
import dev.hemicraft.logistics.terminal.TerminalContent;
import dev.hemicraft.processing.plant.PlantContent;
import dev.hemicraft.HeMiCraft;
import dev.hemicraft.energy.EnergyContent;
import dev.hemicraft.energy.cable.CableBlock;
import dev.hemicraft.energy.cable.CableType;
import dev.hemicraft.energy.storage.StorageTier;
import dev.hemicraft.logistics.LogisticsContent;
import dev.hemicraft.logistics.engine.EngineBlock;
import dev.hemicraft.machine.DirectionalMachineBlock;
import dev.hemicraft.machine.HorizontalMachineBlock;
import dev.hemicraft.processing.ProcessingContent;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.MultiPartGenerator;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.renderer.block.dispatch.VariantMutator;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;

/** Block states and models of the energy and machine modules (cables are multipart, machines are orientable cubes). */
final class EnergyModels {
	private static final TextureSlot CABLE = TextureSlot.create("cable");
	private static final TextureSlot GATE = TextureSlot.create("gate");

	private EnergyModels() {
	}

	static void generate(BlockModelGenerators gen) {
		for (String mode : new String[] {"sensor", "valve"}) {
			new ModelTemplate(Optional.of(HeMiCraft.id("block/template_pipe_gate")), Optional.empty(), GATE)
				.create(HeMiCraft.id("block/pipe_gate_" + mode), new TextureMapping().put(GATE, texture("pipe_gate_" + mode)), gen.modelOutput);
		}
		for (Map.Entry<CableType, CableBlock> entry : EnergyContent.CABLES.entrySet()) {
			if (entry.getKey().canHaveCore()) {
				cored(gen, entry.getValue(), entry.getKey().id(), entry.getKey().thickness());
			} else {
				connectable(gen, entry.getValue(), entry.getKey().id(), entry.getKey().thickness());
			}
		}
		LogisticsContent.ITEM_PIPES.forEach((type, block) -> connectable(gen, block, type.id(), 8));
		LogisticsContent.FLUID_PIPES.forEach((type, block) -> connectable(gen, block, type.fluidId(), 8));
		bottomTop(gen, LogisticsContent.PUMP, "machine_top", "pump_side");
		bottomTop(gen, LogisticsContent.FLOOD_GATE, "machine_top", "flood_gate_side");
		engine(gen, LogisticsContent.REDSTONE_ENGINE.block(), "redstone_engine_side");
		horizontal(gen, LogisticsContent.REFINERY.block(), "refinery_front");
		fluidBlock(gen, dev.hemicraft.logistics.oil.OilContent.OIL.block(), "oil_still");
		fluidBlock(gen, dev.hemicraft.logistics.oil.OilContent.FUEL.block(), "fuel_still");
		engine(gen, LogisticsContent.COMBUSTION_ENGINE.block(), "combustion_engine_side");
		horizontal(gen, LogisticsContent.QUARRY.block(), "quarry_front");
		horizontal(gen, LogisticsContent.MINING_WELL.block(), "mining_well_front");
		horizontal(gen, LogisticsContent.FILLER.block(), "filler_front");
		horizontal(gen, LogisticsContent.FARMING_MACHINE.block(), "farming_machine_front");
		horizontal(gen, LogisticsContent.AUTO_CRAFTER.block(), "auto_crafter_front");
		Identifier miningPipe = new ModelTemplate(Optional.of(HeMiCraft.id("block/template_post_6")), Optional.empty(), CABLE)
			.create(LogisticsContent.MINING_PIPE, new TextureMapping().put(CABLE, texture("mining_pipe")), gen.modelOutput);
		gen.blockStateOutput.accept(MultiVariantGenerator.dispatch(LogisticsContent.MINING_PIPE, BlockModelGenerators.plainVariant(miningPipe)));
		gen.blockStateOutput.accept(MultiVariantGenerator.dispatch(LogisticsContent.LANDMARK, BlockModelGenerators.plainVariant(
			ModelTemplates.TORCH.create(LogisticsContent.LANDMARK, TextureMapping.torch(texture("landmark")), gen.modelOutput))));
		gen.registerSimpleFlatItemModel(LogisticsContent.LANDMARK);
		dev.hemicraft.redstone.RedstoneContent.LAMPS.forEach((color, block) -> lamp(gen, block, color.getName(), false));
		dev.hemicraft.redstone.RedstoneContent.INVERTED_LAMPS.forEach((color, block) -> lamp(gen, block, color.getName(), true));
		dev.hemicraft.redstone.RedstoneContent.FIXTURES.values().forEach(map -> map.forEach((color, block) -> lightFixture(gen, block,
			color.getName())));
		dev.hemicraft.redstone.RedstoneContent.INVERTED_FIXTURES.values().forEach(map -> map.forEach((color, block) -> lightFixture(gen,
			block, color.getName())));
		segmentDisplay(gen);
		Identifier bench = ModelTemplates.CUBE_BOTTOM_TOP.create(dev.hemicraft.redstone.RedstoneContent.PROJECT_BENCH, new TextureMapping()
			.put(TextureSlot.TOP, new Material(Identifier.withDefaultNamespace("block/crafting_table_top")))
			.put(TextureSlot.SIDE, new Material(Identifier.withDefaultNamespace("block/smooth_stone_slab_side")))
			.put(TextureSlot.BOTTOM, new Material(Identifier.withDefaultNamespace("block/smooth_stone"))), gen.modelOutput);
		gen.blockStateOutput.accept(MultiVariantGenerator.dispatch(dev.hemicraft.redstone.RedstoneContent.PROJECT_BENCH,
			BlockModelGenerators.plainVariant(bench)));
		gen.registerSimpleItemModel(dev.hemicraft.redstone.RedstoneContent.PROJECT_BENCH, bench);
		// the real model is emitted from block entity data (PartHostModel); this only gives particles
		gen.blockStateOutput.accept(MultiVariantGenerator.dispatch(dev.hemicraft.redstone.RedstoneContent.PART_HOST,
			BlockModelGenerators.plainVariant(ModelTemplates.PARTICLE_ONLY.create(dev.hemicraft.redstone.RedstoneContent.PART_HOST,
				TextureMapping.particle(texture("wire")), gen.modelOutput))));
		Identifier tank = HeMiCraft.id("block/tank");
		gen.blockStateOutput.accept(MultiVariantGenerator.dispatch(LogisticsContent.TANK, BlockModelGenerators.plainVariant(tank)));
		gen.registerSimpleItemModel(LogisticsContent.TANK, tank);
		Identifier crate = ModelTemplates.CUBE_ORIENTABLE_TOP_BOTTOM.create(LogisticsContent.BULK_CRATE, new TextureMapping()
			.put(TextureSlot.FRONT, texture("bulk_crate_front")).put(TextureSlot.SIDE, texture("bulk_crate_side"))
			.put(TextureSlot.TOP, texture("bulk_crate_side")).put(TextureSlot.BOTTOM, texture("bulk_crate_side"))
			.put(TextureSlot.PARTICLE, texture("bulk_crate_side")), gen.modelOutput);
		gen.blockStateOutput.accept(MultiVariantGenerator.dispatch(LogisticsContent.BULK_CRATE, BlockModelGenerators.plainVariant(crate))
			.with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
		gen.registerSimpleItemModel(LogisticsContent.BULK_CRATE, crate);

		// ADR-0069: detector and splitter cables are whole blocks that change with their state, so is the charge pad
		for (Block block : new Block[]{EnergyContent.DETECTOR_CABLE, EnergyContent.SPLITTER_CABLE}) {
			String name = BuiltInRegistries.BLOCK.getKey(block).getPath();
			Identifier off = ModelTemplates.CUBE_ALL.create(block, TextureMapping.cube(texture(name)), gen.modelOutput);
			Identifier on = ModelTemplates.CUBE_ALL.createWithSuffix(block, "_on", TextureMapping.cube(texture(name + "_on")), gen.modelOutput);
			gen.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(PropertyDispatch.initial(SwitchedCableBlock.POWERED)
				.select(false, BlockModelGenerators.plainVariant(off)).select(true, BlockModelGenerators.plainVariant(on))));
			gen.registerSimpleItemModel(block, off);
		}
		Identifier pad = ModelTemplates.CUBE_BOTTOM_TOP.create(EnergyContent.CHARGE_PAD, new TextureMapping()
			.put(TextureSlot.TOP, texture("charge_pad_top")).put(TextureSlot.SIDE, texture("machine_side")).put(TextureSlot.BOTTOM, texture("machine_top")),
			gen.modelOutput);
		Identifier padOn = ModelTemplates.CUBE_BOTTOM_TOP.createWithSuffix(EnergyContent.CHARGE_PAD, "_active", new TextureMapping()
			.put(TextureSlot.TOP, texture("charge_pad_top_on")).put(TextureSlot.SIDE, texture("machine_side")).put(TextureSlot.BOTTOM, texture("machine_top")),
			gen.modelOutput);
		gen.blockStateOutput.accept(MultiVariantGenerator.dispatch(EnergyContent.CHARGE_PAD).with(PropertyDispatch.initial(ChargePadBlock.ACTIVE)
			.select(false, BlockModelGenerators.plainVariant(pad)).select(true, BlockModelGenerators.plainVariant(padOn))));
		gen.registerSimpleItemModel(EnergyContent.CHARGE_PAD, pad);

		Identifier terminal = ModelTemplates.CUBE_ORIENTABLE_TOP_BOTTOM.create(TerminalContent.TERMINAL, new TextureMapping()
			.put(TextureSlot.FRONT, texture("storage_terminal_front")).put(TextureSlot.SIDE, texture("machine_side"))
			.put(TextureSlot.TOP, texture("machine_top")).put(TextureSlot.BOTTOM, texture("machine_top"))
			.put(TextureSlot.PARTICLE, texture("machine_side")), gen.modelOutput);
		gen.blockStateOutput.accept(MultiVariantGenerator.dispatch(TerminalContent.TERMINAL, BlockModelGenerators.plainVariant(terminal))
			.with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
		gen.registerSimpleItemModel(TerminalContent.TERMINAL, terminal);

		Identifier monitor = ModelTemplates.CUBE_ORIENTABLE_TOP_BOTTOM.create(EnergyContent.ENERGY_MONITOR, new TextureMapping()
			.put(TextureSlot.FRONT, texture("energy_monitor_front")).put(TextureSlot.SIDE, texture("machine_side"))
			.put(TextureSlot.TOP, texture("machine_top")).put(TextureSlot.BOTTOM, texture("machine_top"))
			.put(TextureSlot.PARTICLE, texture("machine_side")), gen.modelOutput);
		gen.blockStateOutput.accept(MultiVariantGenerator.dispatch(EnergyContent.ENERGY_MONITOR, BlockModelGenerators.plainVariant(monitor))
			.with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
		gen.registerSimpleItemModel(EnergyContent.ENERGY_MONITOR, monitor);
		horizontal(gen, EnergyContent.GENERATOR.block(), "generator_front");
		horizontal(gen, EnergyContent.GEOTHERMAL_GENERATOR.block(), "geothermal_generator_front");
		bottomTop(gen, EnergyContent.SOLAR_PANEL.block(), "solar_panel_top", "machine_side");
		bottomTop(gen, EnergyContent.WATER_MILL.block(), "machine_top", "water_mill_side");
		bottomTop(gen, EnergyContent.WIND_MILL.block(), "machine_top", "wind_mill_side");
		Block creative = EnergyContent.CREATIVE_GENERATOR.block();
		gen.registerSimpleItemModel(creative, ModelTemplates.CUBE_ALL.create(creative,
			new TextureMapping().put(TextureSlot.ALL, texture("creative_generator")), gen.modelOutput));
		gen.blockStateOutput.accept(MultiVariantGenerator.dispatch(creative,
			BlockModelGenerators.plainVariant(ModelTemplates.CUBE_ALL.getDefaultModelLocation(creative))));

		for (StorageTier tier : StorageTier.values()) {
			directional(gen, EnergyContent.STORAGE.get(tier).block(), tier.id() + "_front", tier.id() + "_side");
		}
		EnergyContent.TRANSFORMERS.forEach((low, entry) -> {
			String id = low.name().toLowerCase(Locale.ROOT) + "_transformer";
			directional(gen, entry.block(), id + "_front", id + "_side");
		});

		ProcessingContent.RECIPE_MACHINES.forEach((kind, entry) -> horizontal(gen, entry.block(), name(entry.block()) + "_front"));
		horizontal(gen, ProcessingContent.ELECTRIC_FURNACE.block(), "electric_furnace_front");
		horizontal(gen, PlantContent.PLANT.block(), "industrial_plant_front");
		horizontal(gen, ProcessingContent.RECYCLER.block(), "recycler_front");
		horizontal(gen, ProcessingContent.INDUCTION_FURNACE.block(), "induction_furnace_front");
		horizontal(gen, ProcessingContent.CANNING_MACHINE.block(), "canning_machine_front");
		horizontal(gen, dev.hemicraft.matter.MatterContent.MASS_FABRICATOR.block(), "mass_fabricator_front");
		horizontal(gen, dev.hemicraft.nuclear.NuclearContent.NUCLEAR_REACTOR.block(), "nuclear_reactor_front");
		directional(gen, dev.hemicraft.automation.AutomationContent.BLOCK_BREAKER, "block_breaker_front", "automation_side");
		directional(gen, dev.hemicraft.automation.AutomationContent.DEPLOYER, "deployer_front", "automation_side");
		directional(gen, dev.hemicraft.automation.AutomationContent.FRAME_MOTOR.block(), "frame_motor_front", "frame_motor_side");
	}

	private static String name(Block block) {
		return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).getPath();
	}

	private static Material texture(String name) {
		return new Material(HeMiCraft.id("block/" + name));
	}

	/**
	 * Cables and pipes: core plus one arm per connected side; the arm model points north and is rotated to each
	 * direction. {@code size} is the width in pixels (4, 6 or 8).
	 */
	private static void connectable(BlockModelGenerators gen, Block block, String textureName, int size) {
		TextureMapping mapping = new TextureMapping().put(CABLE, texture(textureName)).put(TextureSlot.PARTICLE, texture(textureName));
		Identifier core = new ModelTemplate(Optional.of(HeMiCraft.id("block/template_cable_core_" + size)), Optional.of("_core"), CABLE)
			.create(block, mapping, gen.modelOutput);
		Identifier side = new ModelTemplate(Optional.of(HeMiCraft.id("block/template_cable_side_" + size)), Optional.of("_side"), CABLE)
			.create(block, mapping, gen.modelOutput);
		Identifier inventory = new ModelTemplate(Optional.of(HeMiCraft.id("block/template_cable_inventory_" + size)),
			Optional.of("_inventory"), CABLE).create(block, mapping, gen.modelOutput);
		MultiVariant arm = BlockModelGenerators.plainVariant(side);
		MultiPartGenerator multipart = MultiPartGenerator.multiPart(block).with(BlockModelGenerators.plainVariant(core));
		for (Direction direction : Direction.values()) {
			multipart.with(BlockModelGenerators.condition(PipeBlock.PROPERTY_BY_DIRECTION.get(direction), true),
				arm.with(rotation(direction)));
		}
		if (block instanceof dev.hemicraft.logistics.pipe.AbstractPipeBlock) {
			for (dev.hemicraft.logistics.pipe.PipeGate gate : dev.hemicraft.logistics.pipe.PipeGate.values()) {
				if (gate != dev.hemicraft.logistics.pipe.PipeGate.NONE) {
					multipart.with(BlockModelGenerators.condition(dev.hemicraft.logistics.pipe.AbstractPipeBlock.GATE, gate),
						BlockModelGenerators.plainVariant(HeMiCraft.id("block/pipe_gate_" + gate.getSerializedName())));
				}
			}
		}
		gen.blockStateOutput.accept(multipart);
		gen.registerSimpleItemModel(block, inventory);
	}

	/** Cables that may carry a control core: the same shape, drawn with red alloy stripes when the core is in. */
	private static void cored(BlockModelGenerators gen, Block block, String textureName, int size) {
		MultiPartGenerator multipart = MultiPartGenerator.multiPart(block);
		Identifier inventory = null;
		for (boolean core : new boolean[] {false, true}) {
			String texture = core ? textureName + "_core" : textureName;
			String suffix = core ? "_cored" : "";
			TextureMapping mapping = new TextureMapping().put(CABLE, texture(texture)).put(TextureSlot.PARTICLE, texture(texture));
			Identifier centre = new ModelTemplate(Optional.of(HeMiCraft.id("block/template_cable_core_" + size)), Optional.of(suffix + "_core"), CABLE)
				.create(block, mapping, gen.modelOutput);
			Identifier side = new ModelTemplate(Optional.of(HeMiCraft.id("block/template_cable_side_" + size)), Optional.of(suffix + "_side"), CABLE)
				.create(block, mapping, gen.modelOutput);
			if (!core) {
				inventory = new ModelTemplate(Optional.of(HeMiCraft.id("block/template_cable_inventory_" + size)), Optional.of("_inventory"), CABLE)
					.create(block, mapping, gen.modelOutput);
			}
			multipart.with(BlockModelGenerators.condition().term(CableBlock.CORE, core), BlockModelGenerators.plainVariant(centre));
			MultiVariant arm = BlockModelGenerators.plainVariant(side);
			for (Direction direction : Direction.values()) {
				multipart.with(BlockModelGenerators.condition().term(PipeBlock.PROPERTY_BY_DIRECTION.get(direction), true).term(CableBlock.CORE, core),
					arm.with(rotation(direction)));
			}
		}
		gen.blockStateOutput.accept(multipart);
		gen.registerSimpleItemModel(block, inventory);
	}

	/** Rotation of a north-facing model to {@code direction}. */
	private static VariantMutator rotation(Direction direction) {
		return switch (direction) {
			case NORTH -> variant -> variant;
			case EAST -> BlockModelGenerators.Y_ROT_90;
			case SOUTH -> BlockModelGenerators.Y_ROT_180;
			case WEST -> BlockModelGenerators.Y_ROT_270;
			case UP -> BlockModelGenerators.X_ROT_270;
			case DOWN -> BlockModelGenerators.X_ROT_90;
		};
	}

	/** Front texture faces the player horizontally; the {@code _active} front shows while working. */
	private static void horizontal(BlockModelGenerators gen, Block block, String front) {
		TextureMapping off = machineMapping(front);
		TextureMapping on = machineMapping(front + "_active");
		Identifier offModel = ModelTemplates.CUBE_ORIENTABLE_TOP_BOTTOM.create(block, off, gen.modelOutput);
		Identifier onModel = ModelTemplates.CUBE_ORIENTABLE_TOP_BOTTOM.createWithSuffix(block, "_active", on, gen.modelOutput);
		gen.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
			.with(PropertyDispatch.initial(HorizontalMachineBlock.ACTIVE)
				.select(false, BlockModelGenerators.plainVariant(offModel))
				.select(true, BlockModelGenerators.plainVariant(onModel)))
			.with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
		gen.registerSimpleItemModel(block, offModel);
	}

	private static TextureMapping machineMapping(String front) {
		return new TextureMapping()
			.put(TextureSlot.FRONT, texture(front))
			.put(TextureSlot.SIDE, texture("machine_side"))
			.put(TextureSlot.TOP, texture("machine_top"))
			.put(TextureSlot.BOTTOM, texture("machine_bottom"))
			.put(TextureSlot.PARTICLE, texture("machine_side"));
	}

	private static void bottomTop(BlockModelGenerators gen, Block block, String top, String side) {
		TextureMapping mapping = new TextureMapping()
			.put(TextureSlot.TOP, texture(top))
			.put(TextureSlot.SIDE, texture(side))
			.put(TextureSlot.BOTTOM, texture("machine_bottom"))
			.put(TextureSlot.PARTICLE, texture(side));
		Identifier model = ModelTemplates.CUBE_BOTTOM_TOP.create(block, mapping, gen.modelOutput);
		gen.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, BlockModelGenerators.plainVariant(model)));
		gen.registerSimpleItemModel(block, model);
	}

	/** Lamp: one cube per lit state, shared by the normal and inverted lamp of a colour; the item shows it lit. */
	private static void lamp(BlockModelGenerators gen, Block block, String color, boolean inverted) {
		Identifier off = ModelTemplates.CUBE_ALL.createWithSuffix(block, "_off", TextureMapping.cube(texture("lamp_" + color)), gen.modelOutput);
		Identifier on = ModelTemplates.CUBE_ALL.createWithSuffix(block, "_on", TextureMapping.cube(texture("lamp_" + color + "_on")),
			gen.modelOutput);
		gen.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
			.with(PropertyDispatch.initial(dev.hemicraft.redstone.lamp.LampBlock.LIT)
				.select(false, BlockModelGenerators.plainVariant(off))
				.select(true, BlockModelGenerators.plainVariant(on))));
		gen.registerSimpleItemModel(block, inverted ? off : on);
	}

	private static final TextureSlot LAMP = TextureSlot.create("lamp");
	private static final TextureSlot BASE = TextureSlot.create("base");

	/** Fixture or cage lamp: the floor-standing template turned to its facing, lamp texture lit or not. */
	private static void lightFixture(BlockModelGenerators gen, dev.hemicraft.redstone.lamp.LightFixtureBlock block, String color) {
		boolean cage = block.kind() == dev.hemicraft.redstone.lamp.LightFixtureBlock.Kind.CAGE;
		ModelTemplate template = new ModelTemplate(Optional.of(HeMiCraft.id("block/template_light_" + block.kind().id())), Optional.empty(),
			LAMP, BASE);
		Material base = new Material(Identifier.withDefaultNamespace(cage ? "block/iron_block" : "block/smooth_stone"));
		Identifier off = template.createWithSuffix(block, "_off", new TextureMapping().put(LAMP, texture("lamp_" + color)).put(BASE, base),
			gen.modelOutput);
		Identifier on = template.createWithSuffix(block, "_on", new TextureMapping().put(LAMP, texture("lamp_" + color + "_on")).put(BASE, base),
			gen.modelOutput);
		gen.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
			.with(PropertyDispatch.initial(dev.hemicraft.redstone.lamp.LampBlock.LIT)
				.select(false, BlockModelGenerators.plainVariant(off))
				.select(true, BlockModelGenerators.plainVariant(on)))
			.with(PropertyDispatch.modify(dev.hemicraft.redstone.lamp.LightFixtureBlock.FACING)
				.select(Direction.UP, variant -> variant)
				.select(Direction.DOWN, BlockModelGenerators.X_ROT_180)
				.select(Direction.NORTH, BlockModelGenerators.X_ROT_90)
				.select(Direction.EAST, BlockModelGenerators.X_ROT_90.then(BlockModelGenerators.Y_ROT_90))
				.select(Direction.SOUTH, BlockModelGenerators.X_ROT_90.then(BlockModelGenerators.Y_ROT_180))
				.select(Direction.WEST, BlockModelGenerators.X_ROT_90.then(BlockModelGenerators.Y_ROT_270))));
		gen.registerSimpleItemModel(block, block.inverted() ? off : on);
	}

	/** Segment display: one front texture per digit, turned to face the player who placed it. */
	private static void segmentDisplay(BlockModelGenerators gen) {
		dev.hemicraft.redstone.lamp.SegmentDisplayBlock block = dev.hemicraft.redstone.RedstoneContent.SEGMENT_DISPLAY;
		PropertyDispatch.C1<net.minecraft.client.data.models.MultiVariant, Integer> digits =
			PropertyDispatch.initial(dev.hemicraft.redstone.lamp.SegmentDisplayBlock.VALUE);
		Identifier eight = null;
		for (int value = 0; value < 16; value++) {
			String hex = Integer.toHexString(value);
			Identifier model = ModelTemplates.CUBE_ORIENTABLE.createWithSuffix(block, "_" + hex, new TextureMapping()
				.put(TextureSlot.FRONT, texture("segment_display_" + hex)).put(TextureSlot.SIDE, texture("automation_side"))
				.put(TextureSlot.TOP, texture("automation_side")), gen.modelOutput);
			digits.select(value, BlockModelGenerators.plainVariant(model));
			if (value == 8) {
				eight = model;
			}
		}
		gen.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(digits)
			.with(PropertyDispatch.modify(dev.hemicraft.redstone.lamp.SegmentDisplayBlock.FACING)
				.select(Direction.NORTH, variant -> variant)
				.select(Direction.EAST, BlockModelGenerators.Y_ROT_90)
				.select(Direction.SOUTH, BlockModelGenerators.Y_ROT_180)
				.select(Direction.WEST, BlockModelGenerators.Y_ROT_270)));
		gen.registerSimpleItemModel(block, eight);
	}

	/** Fluid blocks render through the fluid renderer; the model only gives the break particle. */
	private static void fluidBlock(BlockModelGenerators gen, Block block, String particle) {
		Identifier model = ModelTemplates.PARTICLE_ONLY.create(block, TextureMapping.particle(texture(particle)), gen.modelOutput);
		gen.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, BlockModelGenerators.plainVariant(model)));
	}

	/** Engines: front on one of six faces, its heat light chosen by {@link EngineBlock#STAGE}. */
	private static void engine(BlockModelGenerators gen, Block block, String side) {
		PropertyDispatch.C1<MultiVariant, Integer> stages = PropertyDispatch.initial(EngineBlock.STAGE);
		Identifier first = null;
		for (int stage = 0; stage <= 3; stage++) {
			TextureMapping mapping = new TextureMapping()
				.put(TextureSlot.FRONT, texture("engine_front_" + stage))
				.put(TextureSlot.SIDE, texture(side))
				.put(TextureSlot.TOP, texture(side))
				.put(TextureSlot.BOTTOM, texture(side))
				.put(TextureSlot.PARTICLE, texture(side));
			Identifier model = ModelTemplates.CUBE_ORIENTABLE_TOP_BOTTOM.createWithSuffix(block, "_" + stage, mapping, gen.modelOutput);
			stages.select(stage, BlockModelGenerators.plainVariant(model));
			if (first == null) {
				first = model;
			}
		}
		gen.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(stages)
			.with(PropertyDispatch.modify(DirectionalMachineBlock.FACING)
				.select(Direction.NORTH, variant -> variant)
				.select(Direction.EAST, BlockModelGenerators.Y_ROT_90)
				.select(Direction.SOUTH, BlockModelGenerators.Y_ROT_180)
				.select(Direction.WEST, BlockModelGenerators.Y_ROT_270)
				.select(Direction.UP, BlockModelGenerators.X_ROT_270)
				.select(Direction.DOWN, BlockModelGenerators.X_ROT_90)));
		gen.registerSimpleItemModel(block, first);
	}

	/** Front on one of six faces (storage output, transformer high-voltage side), the other faces alike. */
	private static void directional(BlockModelGenerators gen, Block block, String front, String side) {
		TextureMapping mapping = new TextureMapping()
			.put(TextureSlot.FRONT, texture(front))
			.put(TextureSlot.SIDE, texture(side))
			.put(TextureSlot.TOP, texture(side))
			.put(TextureSlot.BOTTOM, texture(side))
			.put(TextureSlot.PARTICLE, texture(side));
		Identifier model = ModelTemplates.CUBE_ORIENTABLE_TOP_BOTTOM.create(block, mapping, gen.modelOutput);
		gen.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, BlockModelGenerators.plainVariant(model))
			.with(PropertyDispatch.modify(DirectionalMachineBlock.FACING)
				.select(Direction.NORTH, variant -> variant)
				.select(Direction.EAST, BlockModelGenerators.Y_ROT_90)
				.select(Direction.SOUTH, BlockModelGenerators.Y_ROT_180)
				.select(Direction.WEST, BlockModelGenerators.Y_ROT_270)
				.select(Direction.UP, BlockModelGenerators.X_ROT_270)
				.select(Direction.DOWN, BlockModelGenerators.X_ROT_90)));
		gen.registerSimpleItemModel(block, model);
	}
}

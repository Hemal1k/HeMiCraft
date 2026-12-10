package dev.hemicraft.processing.plant;

import dev.hemicraft.HeMiCraft;
import dev.hemicraft.api.energy.EnergyApi;
import dev.hemicraft.core.registry.Reg;
import dev.hemicraft.core.registry.Tab;
import dev.hemicraft.machine.Machines;
import java.util.Set;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import team.reborn.energy.api.EnergyStorage;

/** The industrial plant (ADR-0060). */
public final class PlantContent {
	public static final Machines.Entry<PlantBlockEntity> PLANT = Machines.register("industrial_plant", "Industrial Plant",
		PlantBlock::new, PlantBlockEntity::new, Machines.properties(), Tab.MACHINES, null);
	public static final PlantPortBlock PORT = Reg.block("plant_port", PlantPortBlock::new, Machines.properties(), "Plant Port",
		Reg.BlockModel.CUBE, Tab.MACHINES);
	public static final BlockEntityType<PlantPortBlockEntity> PORT_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
		HeMiCraft.id("plant_port"), new BlockEntityType<>(PlantPortBlockEntity::new, Set.<Block>of(PORT)));

	private PlantContent() {
	}

	public static void init() {
		EnergyApi.SINK.registerForBlockEntity((port, side) -> port.forward(EnergyApi.SINK, side), PORT_ENTITY);
		EnergyStorage.SIDED.registerForBlockEntity((port, side) -> port.forward(EnergyStorage.SIDED, side), PORT_ENTITY);
		ItemStorage.SIDED.registerForBlockEntity((port, side) -> port.forward(ItemStorage.SIDED, side), PORT_ENTITY);
	}
}

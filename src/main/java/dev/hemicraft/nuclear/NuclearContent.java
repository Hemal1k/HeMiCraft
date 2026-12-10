package dev.hemicraft.nuclear;

import static dev.hemicraft.machine.MachineLayout.slot;

import dev.hemicraft.core.registry.Reg;
import dev.hemicraft.core.registry.Tab;
import dev.hemicraft.machine.HorizontalMachineBlock;
import dev.hemicraft.machine.MachineLayout;
import dev.hemicraft.machine.MachineLayout.SlotKind;
import dev.hemicraft.machine.MachineMenu;
import dev.hemicraft.machine.Machines;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;

/** Phase 9 nuclear reactor, chambers and reactor components (ADR-0023). */
public final class NuclearContent {
	private static final Map<ReactorComponent, ReactorComponentItem> PARTS = new EnumMap<>(ReactorComponent.class);

	public static final ReactorComponentItem URANIUM_FUEL_ROD = part(ReactorComponent.URANIUM_ROD, "uranium_fuel_rod",
		"Uranium Fuel Rod");
	public static final ReactorComponentItem DUAL_URANIUM_FUEL_ROD = part(ReactorComponent.DUAL_URANIUM_ROD, "dual_uranium_fuel_rod",
		"Dual Uranium Fuel Rod");
	public static final ReactorComponentItem QUAD_URANIUM_FUEL_ROD = part(ReactorComponent.QUAD_URANIUM_ROD, "quad_uranium_fuel_rod",
		"Quad Uranium Fuel Rod");
	public static final ReactorComponentItem MOX_FUEL_ROD = part(ReactorComponent.MOX_ROD, "mox_fuel_rod",
		"MOX Fuel Rod");
	public static final ReactorComponentItem DUAL_MOX_FUEL_ROD = part(ReactorComponent.DUAL_MOX_ROD, "dual_mox_fuel_rod",
		"Dual MOX Fuel Rod");
	public static final ReactorComponentItem QUAD_MOX_FUEL_ROD = part(ReactorComponent.QUAD_MOX_ROD, "quad_mox_fuel_rod",
		"Quad MOX Fuel Rod");
	public static final ReactorComponentItem DEPLETED_URANIUM_FUEL_ROD = part(ReactorComponent.DEPLETED_URANIUM_ROD,
		"depleted_uranium_fuel_rod", "Depleted Uranium Fuel Rod");
	public static final ReactorComponentItem DEPLETED_DUAL_URANIUM_FUEL_ROD = part(ReactorComponent.DEPLETED_DUAL_URANIUM_ROD,
		"depleted_dual_uranium_fuel_rod", "Depleted Dual Uranium Fuel Rod");
	public static final ReactorComponentItem DEPLETED_QUAD_URANIUM_FUEL_ROD = part(ReactorComponent.DEPLETED_QUAD_URANIUM_ROD,
		"depleted_quad_uranium_fuel_rod", "Depleted Quad Uranium Fuel Rod");
	public static final ReactorComponentItem DEPLETED_MOX_FUEL_ROD = part(ReactorComponent.DEPLETED_MOX_ROD,
		"depleted_mox_fuel_rod", "Depleted MOX Fuel Rod");
	public static final ReactorComponentItem DEPLETED_DUAL_MOX_FUEL_ROD = part(ReactorComponent.DEPLETED_DUAL_MOX_ROD,
		"depleted_dual_mox_fuel_rod", "Depleted Dual MOX Fuel Rod");
	public static final ReactorComponentItem DEPLETED_QUAD_MOX_FUEL_ROD = part(ReactorComponent.DEPLETED_QUAD_MOX_ROD,
		"depleted_quad_mox_fuel_rod", "Depleted Quad MOX Fuel Rod");
	public static final ReactorComponentItem NEUTRON_REFLECTOR = part(ReactorComponent.NEUTRON_REFLECTOR, "neutron_reflector",
		"Neutron Reflector");
	public static final ReactorComponentItem THICK_NEUTRON_REFLECTOR = part(ReactorComponent.THICK_NEUTRON_REFLECTOR,
		"thick_neutron_reflector", "Thick Neutron Reflector");
	public static final ReactorComponentItem IRIDIUM_NEUTRON_REFLECTOR = part(ReactorComponent.IRIDIUM_NEUTRON_REFLECTOR,
		"iridium_neutron_reflector", "Iridium Neutron Reflector");
	public static final ReactorComponentItem HEAT_VENT = part(ReactorComponent.HEAT_VENT, "heat_vent", "Heat Vent");
	public static final ReactorComponentItem REACTOR_HEAT_VENT = part(ReactorComponent.REACTOR_HEAT_VENT, "reactor_heat_vent",
		"Reactor Heat Vent");
	public static final ReactorComponentItem OVERCLOCKED_HEAT_VENT = part(ReactorComponent.OVERCLOCKED_HEAT_VENT,
		"overclocked_heat_vent", "Overclocked Heat Vent");
	public static final ReactorComponentItem ADVANCED_HEAT_VENT = part(ReactorComponent.ADVANCED_HEAT_VENT, "advanced_heat_vent",
		"Advanced Heat Vent");
	public static final ReactorComponentItem COMPONENT_HEAT_VENT = part(ReactorComponent.COMPONENT_HEAT_VENT, "component_heat_vent",
		"Component Heat Vent");
	public static final ReactorComponentItem HEAT_EXCHANGER = part(ReactorComponent.HEAT_EXCHANGER, "heat_exchanger",
		"Heat Exchanger");
	public static final ReactorComponentItem ADVANCED_HEAT_EXCHANGER = part(ReactorComponent.ADVANCED_HEAT_EXCHANGER,
		"advanced_heat_exchanger", "Advanced Heat Exchanger");
	public static final ReactorComponentItem REACTOR_HEAT_EXCHANGER = part(ReactorComponent.REACTOR_HEAT_EXCHANGER,
		"reactor_heat_exchanger", "Reactor Heat Exchanger");
	public static final ReactorComponentItem COMPONENT_HEAT_EXCHANGER = part(ReactorComponent.COMPONENT_HEAT_EXCHANGER,
		"component_heat_exchanger", "Component Heat Exchanger");
	public static final ReactorComponentItem COOLANT_CELL_10K = part(ReactorComponent.COOLANT_CELL_10K, "coolant_cell_10k",
		"10k Coolant Cell");
	public static final ReactorComponentItem COOLANT_CELL_30K = part(ReactorComponent.COOLANT_CELL_30K, "coolant_cell_30k",
		"30k Coolant Cell");
	public static final ReactorComponentItem COOLANT_CELL_60K = part(ReactorComponent.COOLANT_CELL_60K, "coolant_cell_60k",
		"60k Coolant Cell");
	public static final ReactorComponentItem REACTOR_PLATING = part(ReactorComponent.REACTOR_PLATING, "reactor_plating",
		"Reactor Plating");
	public static final ReactorComponentItem HEAT_CAPACITY_REACTOR_PLATING = part(ReactorComponent.HEAT_CAPACITY_REACTOR_PLATING,
		"heat_capacity_reactor_plating", "Heat-Capacity Reactor Plating");
	public static final ReactorComponentItem CONTAINMENT_REACTOR_PLATING = part(ReactorComponent.CONTAINMENT_REACTOR_PLATING,
		"containment_reactor_plating", "Containment Reactor Plating");
	public static final Item PLUTONIUM = Reg.item("plutonium", "Plutonium", Reg.ItemModel.FLAT, Tab.MACHINES);

	public static final MachineLayout REACTOR_LAYOUT = new MachineLayout(reactorSlots(), null, null, null, MachineLayout.Info.REACTOR);
	public static final MenuType<MachineMenu> REACTOR_MENU = Machines.menu("nuclear_reactor", REACTOR_LAYOUT);
	public static final Machines.Entry<ReactorBlockEntity> NUCLEAR_REACTOR = Machines.register("nuclear_reactor",
		"Nuclear Reactor", HorizontalMachineBlock::new, ReactorBlockEntity::new,
		Machines.properties(), Tab.MACHINES, null);
	public static final ReactorChamberBlock REACTOR_CHAMBER = Reg.block("reactor_chamber", ReactorChamberBlock::new,
		Machines.properties(), "Reactor Chamber", Reg.BlockModel.CUBE, Tab.MACHINES);

	private NuclearContent() {
	}

	private static ReactorComponentItem part(ReactorComponent component, String name, String en) {
		ReactorComponentItem item = Reg.item(name, p -> new ReactorComponentItem(component, p), new Item.Properties(),
			en, Reg.ItemModel.FLAT, Tab.MACHINES);
		PARTS.put(component, item);
		return item;
	}

	/** The item of a reactor component. */
	public static ReactorComponentItem item(ReactorComponent component) {
		return PARTS.get(component);
	}

	public static Map<ReactorComponent, ReactorComponentItem> parts() {
		return Collections.unmodifiableMap(PARTS);
	}

	/** 6 rows of 9 slots; columns beyond the reactor's size are locked. */
	private static List<MachineLayout.SlotSpec> reactorSlots() {
		List<MachineLayout.SlotSpec> slots = new ArrayList<>(ReactorSim.SLOTS);
		for (int row = 0; row < ReactorSim.ROWS; row++) {
			for (int column = 0; column < ReactorSim.MAX_COLUMNS; column++) {
				slots.add(slot(8 + column * 18, 18 + row * 18, SlotKind.INPUT));
			}
		}
		return slots;
	}

	public static void init() {
		ReactorChamberBlock.register(REACTOR_CHAMBER);
	}
}

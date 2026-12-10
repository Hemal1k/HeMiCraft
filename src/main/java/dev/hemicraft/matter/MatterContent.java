package dev.hemicraft.matter;

import static dev.hemicraft.machine.MachineLayout.at;
import static dev.hemicraft.machine.MachineLayout.slot;

import dev.hemicraft.core.registry.Reg;
import dev.hemicraft.core.registry.Tab;
import dev.hemicraft.machine.HorizontalMachineBlock;
import dev.hemicraft.machine.MachineLayout;
import dev.hemicraft.machine.MachineLayout.SlotKind;
import dev.hemicraft.machine.MachineMenu;
import dev.hemicraft.machine.Machines;
import java.util.List;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

/** Phase 9 matter: UU matter and the mass fabricator (ADR-0022). UU recipes are plain crafting recipes (datagen). */
public final class MatterContent {
	public static final Item UU_MATTER = Reg.item("uu_matter", Item::new, new Item.Properties().rarity(Rarity.RARE),
		"UU-Matter", Reg.ItemModel.FLAT, Tab.MACHINES);

	public static final MachineLayout MASS_FABRICATOR_LAYOUT = new MachineLayout(
		List.of(slot(56, 35, SlotKind.INPUT), slot(116, 35, SlotKind.OUTPUT)), at(8, 17), at(82, 35), null,
		MachineLayout.Info.CONSUMPTION);
	public static final MenuType<MachineMenu> MASS_FABRICATOR_MENU = Machines.menu("mass_fabricator", MASS_FABRICATOR_LAYOUT);
	public static final Machines.Entry<MassFabricatorBlockEntity> MASS_FABRICATOR = Machines.register("mass_fabricator",
		"Mass Fabricator", HorizontalMachineBlock::new, MassFabricatorBlockEntity::new,
		Machines.properties(), Tab.MACHINES, null);

	private MatterContent() {
	}

	public static void init() {
	}
}

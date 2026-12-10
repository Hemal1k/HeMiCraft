package dev.hemicraft.compat.rei;

import dev.hemicraft.HeMiCraft;
import dev.hemicraft.machine.recipe.MachineRecipe;
import dev.hemicraft.machine.recipe.MachineRecipeKind;
import me.shedaniel.rei.api.common.display.DisplaySerializerRegistry;
import me.shedaniel.rei.api.common.plugins.REICommonPlugin;
import me.shedaniel.rei.api.common.registry.display.ServerDisplayRegistry;

/** REI common plugin: builds machine recipe displays on the server; REI sends them to clients. */
public final class HCReiCommonPlugin implements REICommonPlugin {
	@Override
	public void registerDisplaySerializer(DisplaySerializerRegistry registry) {
		registry.register(HeMiCraft.id("machine"), MachineDisplay.SERIALIZER);
	}

	@Override
	public void registerDisplays(ServerDisplayRegistry registry) {
		for (MachineRecipeKind kind : MachineRecipeKind.values()) {
			registry.beginRecipeFiller(MachineRecipe.class).filterType(kind.type()).fill(MachineDisplay::of);
		}
	}
}

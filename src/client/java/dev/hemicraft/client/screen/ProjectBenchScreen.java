package dev.hemicraft.client.screen;

import dev.hemicraft.redstone.bench.ProjectBenchMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/** Project bench screen (ADR-0034), put together from {@link Panels}. */
public class ProjectBenchScreen extends AbstractContainerScreen<ProjectBenchMenu> {
	public ProjectBenchScreen(ProjectBenchMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, 176, ProjectBenchMenu.HEIGHT);
		inventoryLabelY = imageHeight - 94;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(graphics, mouseX, mouseY, partialTick);
		int x = leftPos;
		int y = topPos;
		Panels.panel(graphics, x, y, imageWidth, imageHeight);
		for (Slot slot : menu.slots) {
			if (slot.index == ProjectBenchMenu.RESULT) {
				Panels.sunken(graphics, x + slot.x - 5, y + slot.y - 5, 26, 26);
			} else {
				Panels.slot(graphics, x + slot.x - 1, y + slot.y - 1);
			}
		}
		Panels.arrow(graphics, x + 90, y + 35, 0);
	}
}

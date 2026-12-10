package dev.hemicraft.client.screen;

import dev.hemicraft.backpack.BackpackMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/** Backpack screen (ADR-0038), put together from {@link Panels}, with the modules in a tab on the right. */
public class BackpackScreen extends AbstractContainerScreen<BackpackMenu> {
	public BackpackScreen(BackpackMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, BackpackMenu.MODULES_X + 26, BackpackMenu.inventoryY(menu.tier()) + 83);
		inventoryLabelY = BackpackMenu.inventoryY(menu.tier()) - 11;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(graphics, mouseX, mouseY, partialTick);
		Panels.panel(graphics, leftPos, topPos, BackpackMenu.WIDTH, imageHeight);
		Panels.panel(graphics, leftPos + BackpackMenu.MODULES_X, topPos, 26, 10 + menu.tier().modules * 18);
		for (Slot slot : menu.slots) {
			Panels.slot(graphics, leftPos + slot.x - 1, topPos + slot.y - 1);
		}
	}
}

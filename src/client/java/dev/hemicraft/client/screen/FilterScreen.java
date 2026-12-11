package dev.hemicraft.client.screen;

import dev.hemicraft.logistics.pipe.FilterMenu;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/** Filter of a pipe. The rows of a sorting filter begin with the block their items go to. */
public class FilterScreen extends AbstractContainerScreen<FilterMenu> {
	public static final String SIDE = "gui.hemicraft.side.";
	private static final int TEXT = 0xFF404040;
	private static final int ICON_X = 8;

	/** The pipe, taken from what the player was looking at. */
	private final @Nullable BlockPos pipe;

	public FilterScreen(FilterMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, menu.left() + 168, menu.inventoryY() + 82);
		inventoryLabelX = menu.left();
		inventoryLabelY = menu.inventoryY() - 11;
		pipe = Minecraft.getInstance().hitResult instanceof BlockHitResult hit ? hit.getBlockPos() : null;
	}

	private Block neighbor(int row) {
		return minecraft.level.getBlockState(pipe.relative(Direction.from3DDataValue(row))).getBlock();
	}

	/** Puts an item from a recipe viewer into a slot. */
	public void set(int slot, ItemStack stack) {
		menu.set(slot, stack);
		ClientPlayNetworking.send(new FilterMenu.SetPayload(menu.containerId, slot, stack.copyWithCount(1)));
	}

	public Rect2i area(int slot) {
		Slot at = menu.slots.get(slot);
		return new Rect2i(leftPos + at.x, topPos + at.y, 16, 16);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics) {
		super.extractBackground(graphics);
		Panels.panel(graphics, leftPos, topPos, imageWidth, imageHeight);
		for (Slot slot : menu.slots) {
			Panels.slot(graphics, leftPos + slot.x - 1, topPos + slot.y - 1);
		}
		for (int row = 0; menu.sorting() && row < 6; row++) {
			ItemStack icon = pipe == null ? ItemStack.EMPTY : new ItemStack(neighbor(row));
			int y = topPos + 18 + row * 18;
			if (icon.isEmpty()) {
				graphics.text(font, side(row).getString().substring(0, 1), leftPos + ICON_X + 5, y + 4, TEXT, false);
			} else {
				graphics.item(icon, leftPos + ICON_X, y);
			}
		}
	}

	private static Component side(int row) {
		return Component.translatable(SIDE + Direction.from3DDataValue(row).getSerializedName());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);
		extractExtraTooltips(graphics, graphics.mouseX(), graphics.mouseY());
	}

	/** Tooltips of this screen's own areas, drawn after the rest. */
	private void extractExtraTooltips(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		for (int row = 0; menu.sorting() && row < 6; row++) {
			if (isHovering(ICON_X, 18 + row * 18, 16, 16, mouseX, mouseY)) {
				Component text = pipe == null || neighbor(row).defaultBlockState().isAir() ? side(row)
					: Component.translatable("gui.hemicraft.sides", side(row), neighbor(row).getName());
				graphics.setTooltipForNextFrame(font, text, mouseX, mouseY);
			}
		}
	}
}

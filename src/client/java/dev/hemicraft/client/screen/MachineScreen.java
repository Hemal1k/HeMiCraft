package dev.hemicraft.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import java.util.ArrayList;
import dev.hemicraft.client.compat.MachineRecipeViews;
import dev.hemicraft.client.compat.RecipeViewerHooks;
import dev.hemicraft.client.guide.RecipeScreen;
import dev.hemicraft.energy.EnergyText;
import dev.hemicraft.machine.MachineLayout;
import dev.hemicraft.machine.MachineBlockEntity;
import dev.hemicraft.machine.MachineMenu;
import dev.hemicraft.machine.MachineSides;
import dev.hemicraft.machine.MachineText;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * Screen of every machine. The background is put together from {@link Panels} as the menu's {@link MachineLayout} says,
 * so new machines need no GUI texture.
 */
public class MachineScreen extends AbstractContainerScreen<MachineMenu> {
	private static final int ENERGY = 0xFFE83A2C;
	private static final int ENERGY_EMPTY = 0xFF2C1214;
	private static final int HEAT = 0xFFFF7A1E;
	private static final int HEAT_EMPTY = 0xFF2E1A10;
	private static final int TEXT = 0xFF404040;

	public static final int BAR_WIDTH = 12;
	public static final int BAR_HEIGHT = 52;
	public static final int BUTTON_SIZE = 16;
	/** Button icons by redstone mode: ignore, needs a signal, needs no signal. */
	private static final ItemStack[] REDSTONE_ICONS = {new ItemStack(Items.GUNPOWDER), new ItemStack(Items.REDSTONE_TORCH),
		new ItemStack(Items.LEVER)};
	/** Button icons by filler pattern: fill, clear, box, frame, pyramid, flatten. */
	private static final ItemStack[] FILLER_ICONS = {new ItemStack(Items.STONE), new ItemStack(Items.BARRIER),
		new ItemStack(Items.GLASS), new ItemStack(Items.SCAFFOLDING), new ItemStack(Items.SANDSTONE_STAIRS),
		new ItemStack(Items.GRASS_BLOCK)};

	private static final int LOCKED = 0xC0303030;
	/** Translation key of the reactor hull heat shown on its screen. */
	public static final String REACTOR_HEAT = "gui.hemicraft.reactor.heat";

	/** Tooltip of the progress arrow. */
	public static final String RECIPES = "gui.hemicraft.machine.recipes";
	public static final String OVERVOLTAGE = "gui.hemicraft.overvoltage";
	public static final String OVERVOLTAGE_HELP = "gui.hemicraft.overvoltage.help";
	/** Tooltip of the button that opens the sides. */
	public static final String SIDES = "gui.hemicraft.sides.button";
	private static final ItemStack SIDES_ICON = new ItemStack(Items.HOPPER);
	/** Where the sides lie on their panel: the machine unfolded, its back at the lower right. */
	private static final MachineLayout.Point[] SIDE_PLACES = {MachineLayout.at(1, 1), MachineLayout.at(2, 2), MachineLayout.at(0, 1),
		MachineLayout.at(2, 1), MachineLayout.at(1, 0), MachineLayout.at(1, 2)};
	/** Colours and letters of the side modes. */
	private static final int[] SIDE_COLORS = {0xFF5E6470, 0xFF2F6FB5, 0xFFC8741E, 0xFF26282E};
	private static final String[] SIDE_LETTERS = {"IO", "I", "O", "-"};
	private static final int SIDES_WIDTH = 68;
	private static boolean sidesOpen;

	/** The machine the player was looking at when the screen opened; its arrow leads to its recipes. */
	private final @Nullable Block machine;

	public MachineScreen(MachineMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, 176, menu.layout().inventoryY() + 82);
		inventoryLabelY = imageHeight - 94;
		Minecraft client = Minecraft.getInstance();
		Block target = client.level != null && client.hitResult instanceof BlockHitResult hit ? client.level.getBlockState(hit.getBlockPos()).getBlock() : null;
		machine = target != null && menu.layout().progress() != null && MachineRecipeViews.hasRecipes(target) ? target : null;
	}

	private boolean filler() {
		return menu.layout().info() == MachineLayout.Info.FILLER;
	}

	private boolean reactor() {
		return menu.layout().info() == MachineLayout.Info.REACTOR;
	}

	/** What the sides take up next to the window, for recipe viewers; null without them. */
	public @Nullable Rect2i sidesArea() {
		return !menu.layout().sides() ? null : sidesOpen ? new Rect2i(leftPos - SIDES_WIDTH, topPos, SIDES_WIDTH, SIDES_WIDTH + 18)
			: new Rect2i(leftPos - 22, topPos, 22, 24);
	}

	private boolean overSidesButton(double mouseX, double mouseY) {
		return menu.layout().sides() && isHovering(-19, 4, BUTTON_SIZE, BUTTON_SIZE, mouseX, mouseY);
	}

	/** The side whose button the mouse is on, or -1. */
	private int overSide(double mouseX, double mouseY) {
		for (int i = 0; sidesOpen && menu.layout().sides() && i < SIDE_PLACES.length; i++) {
			if (isHovering(sideX(i), sideY(i), BUTTON_SIZE, BUTTON_SIZE, mouseX, mouseY)) {
				return i;
			}
		}
		return -1;
	}

	private static int sideX(int side) {
		return 8 - SIDES_WIDTH + SIDE_PLACES[side].x() * 18;
	}

	private static int sideY(int side) {
		return 25 + SIDE_PLACES[side].y() * 18;
	}

	private void extractSides(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		Rect2i area = sidesArea();
		if (area == null) {
			return;
		}
		Panels.panel(graphics, area.getX(), area.getY(), area.getWidth(), area.getHeight());
		Panels.button(graphics, leftPos - 20, topPos + 3, BUTTON_SIZE + 2, overSidesButton(mouseX, mouseY));
		graphics.item(SIDES_ICON, leftPos - 19, topPos + 4);
		for (int i = 0; sidesOpen && i < SIDE_PLACES.length; i++) {
			int x = leftPos + sideX(i);
			int y = topPos + sideY(i);
			int mode = MachineSides.get(menu.sides(), MachineSides.Side.values()[i]).ordinal();
			Panels.button(graphics, x - 1, y - 1, BUTTON_SIZE + 2, overSide(mouseX, mouseY) == i);
			graphics.fill(x + 1, y + 1, x + 15, y + 15, SIDE_COLORS[mode]);
			graphics.text(font, SIDE_LETTERS[mode], x + 8 - font.width(SIDE_LETTERS[mode]) / 2, y + 4, 0xFFFFFFFF, true);
		}
	}

	@Override
	protected boolean hasClickedOutside(double mouseX, double mouseY) {
		Rect2i area = sidesArea();
		return super.hasClickedOutside(mouseX, mouseY) && (area == null || !area.contains((int) mouseX, (int) mouseY));
	}

	private boolean overArrow(double mouseX, double mouseY) {
		MachineLayout.Point arrow = menu.layout().progress();
		return machine != null && isHovering(arrow.x(), arrow.y(), 22, 16, mouseX, mouseY);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics) {
		int mouseX = graphics.mouseX();
		int mouseY = graphics.mouseY();
		super.extractBackground(graphics);
		int x = leftPos;
		int y = topPos;
		extractSides(graphics, mouseX, mouseY);
		Panels.panel(graphics, x, y, imageWidth, imageHeight);
		for (Slot slot : menu.slots) {
			Panels.slot(graphics, x + slot.x - 1, y + slot.y - 1);
		}
		MachineLayout layout = menu.layout();
		if (layout.energy() != null) {
			int bx = x + layout.energy().x();
			int by = y + layout.energy().y();
			Panels.sunken(graphics, bx - 1, by - 1, BAR_WIDTH + 2, BAR_HEIGHT + 2);
			graphics.fill(bx, by, bx + BAR_WIDTH, by + BAR_HEIGHT, ENERGY_EMPTY);
			long capacity = menu.capacity();
			int filled = capacity <= 0 ? 0 : (int) Math.min(BAR_HEIGHT, BAR_HEIGHT * menu.stored() / capacity);
			Panels.bar(graphics, bx, by + BAR_HEIGHT - filled, bx + BAR_WIDTH, by + BAR_HEIGHT, ENERGY, 4, true);
		}
		if (layout.fuel() != null) {
			Panels.flame(graphics, x + layout.fuel().x(), y + layout.fuel().y(), menu.progress());
		}
		if (layout.progress() != null) {
			Panels.arrow(graphics, x + layout.progress().x(), y + layout.progress().y(), menu.progress());
		}
		if (reactor()) {
			int size = layout.size();
			for (int i = 0; i < size; i++) {
				Slot slot = menu.slots.get(i);
				if (i % 9 >= menu.mode()) {
					graphics.fill(x + slot.x, y + slot.y, x + slot.x + 16, y + slot.y + 16, LOCKED);
				}
			}
			int barY = y + layout.inventoryY() - 29;
			Panels.sunken(graphics, x + 7, barY - 1, 164, 7);
			graphics.fill(x + 8, barY, x + 170, barY + 5, HEAT_EMPTY);
			Panels.bar(graphics, x + 8, barY, x + 8 + 162 * Math.clamp(menu.progress(), 0, 1000) / 1000, barY + 5, HEAT, 6, false);
		}
		if (layout.redstone() != null) {
			int rx = x + layout.redstone().x();
			int ry = y + layout.redstone().y();
			Panels.button(graphics, rx - 1, ry - 1, BUTTON_SIZE + 2,
				isHovering(layout.redstone().x(), layout.redstone().y(), BUTTON_SIZE, BUTTON_SIZE, mouseX, mouseY));
			ItemStack[] icons = filler() ? FILLER_ICONS : REDSTONE_ICONS;
			graphics.item(icons[Math.clamp(menu.mode(), 0, icons.length - 1)], rx, ry);
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		MachineLayout.Point redstone = menu.layout().redstone();
		if (redstone != null && isHovering(redstone.x(), redstone.y(), BUTTON_SIZE, BUTTON_SIZE, event.x(), event.y())
				&& menu.clickMenuButton(minecraft.player, MachineBlockEntity.BUTTON_REDSTONE)) {
			minecraft.gameMode.handleInventoryButtonClick(menu.containerId, MachineBlockEntity.BUTTON_REDSTONE);
			return true;
		}
		if (overSidesButton(event.x(), event.y())) {
			sidesOpen = !sidesOpen;
			return true;
		}
		int side = overSide(event.x(), event.y());
		if (side >= 0) {
			int button = MachineBlockEntity.BUTTON_SIDES + side + (event.button() == InputConstants.MOUSE_BUTTON_RIGHT ? 6 : 0);
			if (menu.clickMenuButton(minecraft.player, button)) {
				minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
			}
			return true;
		}
		if (overArrow(event.x(), event.y())) {
			ItemStack stack = new ItemStack(machine);
			if (!RecipeViewerHooks.showItem.test(stack, true)) {
				minecraft.gui.setScreen(new RecipeScreen(this, stack, true));
			}
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics) {
		super.extractLabels(graphics);
		Component info = switch (menu.layout().info()) {
			case NONE -> null;
			case GENERATION -> EnergyText.rate(menu.rate());
			case TRANSFORMER -> Component.translatable(menu.rate() == 1 ? EnergyText.STEP_UP : EnergyText.STEP_DOWN);
			case CONSUMPTION -> menu.rate() > 0 ? EnergyText.rate(menu.rate()) : null;
			case FILLER -> Component.literal(menu.progress() / 10 + " %" + (menu.rate() > 0 ? " · " : ""))
				.append(menu.rate() > 0 ? EnergyText.rate(menu.rate()) : Component.empty());
			case ENGINE -> EnergyText.rate(menu.rate()).copy().append(" · ").append(Component.translatable(EnergyText.HEAT, menu.mode()));
			case REACTOR -> EnergyText.rate(menu.rate()).copy().append(" · ")
				.append(Component.translatable(REACTOR_HEAT, String.format(java.util.Locale.ROOT, "%.1f", menu.progress() / 10.0)));
		};
		if (menu.overvoltage() != null) {
			info = Component.translatable(OVERVOLTAGE);
			graphics.text(font, info, imageWidth - 8 - font.width(info), titleLabelY, 0xFFC02020, false);
		} else if (info != null && reactor()) {
			graphics.text(font, info, 8, menu.layout().inventoryY() - 21, TEXT, false);
		} else if (info != null) {
			graphics.text(font, info, imageWidth - 8 - font.width(info), titleLabelY, TEXT, false);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);
		extractExtraTooltips(graphics, graphics.mouseX(), graphics.mouseY());
	}

	/** Tooltips of this screen's own areas, drawn after the rest. */
	private void extractExtraTooltips(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		MachineLayout.Point energy = menu.layout().energy();
		if (energy != null && isHovering(energy.x(), energy.y(), BAR_WIDTH, BAR_HEIGHT, mouseX, mouseY)) {
			List<Component> lines = new ArrayList<>(List.of(EnergyText.storedOf(menu.stored(), menu.capacity())));
			if (menu.overvoltage() != null) {
				lines.add(Component.translatable(OVERVOLTAGE_HELP, menu.overvoltage().name(), menu.overvoltage().tolerance()).withStyle(ChatFormatting.RED));
			}
			graphics.setTooltipForNextFrame(font, lines, java.util.Optional.empty(),
				mouseX, mouseY);
		}
		if (overSidesButton(mouseX, mouseY)) {
			graphics.setTooltipForNextFrame(font, Component.translatable(SIDES), mouseX, mouseY);
		}
		int side = overSide(mouseX, mouseY);
		if (side >= 0) {
			graphics.setTooltipForNextFrame(font, MachineSides.text(menu.sides(), MachineSides.Side.values()[side]), mouseX, mouseY);
		}
		if (overArrow(mouseX, mouseY)) {
			graphics.setTooltipForNextFrame(font, Component.translatable(RECIPES), mouseX, mouseY);
		}
		MachineLayout.Point redstone = menu.layout().redstone();
		if (redstone != null && isHovering(redstone.x(), redstone.y(), BUTTON_SIZE, BUTTON_SIZE, mouseX, mouseY)) {
			graphics.setTooltipForNextFrame(font, List.of(filler() ? MachineText.fillerPattern(menu.mode()) : MachineText.redstoneMode(menu.mode())),
				java.util.Optional.empty(), mouseX, mouseY);
		}
	}
}

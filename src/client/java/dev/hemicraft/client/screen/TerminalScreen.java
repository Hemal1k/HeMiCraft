package dev.hemicraft.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hemicraft.HeMiCraft;
import dev.hemicraft.logistics.terminal.TerminalMenu;
import dev.hemicraft.logistics.terminal.TerminalPackets.Action;
import dev.hemicraft.logistics.terminal.TerminalPackets.Click;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Everything in the chests of a network: search, take, put away, craft. */
public final class TerminalScreen extends AbstractContainerScreen<TerminalMenu> {
	public static final String TEXT = "gui." + HeMiCraft.MOD_ID + ".terminal.";
	private static final Identifier SCROLLER = Identifier.withDefaultNamespace("container/creative_inventory/scroller");
	private static final Identifier SCROLLER_DISABLED = Identifier.withDefaultNamespace("container/creative_inventory/scroller_disabled");
	private static final int LEFT = 8;
	private static final int LIST_WIDTH = TerminalMenu.COLUMNS * 18;
	private static final int LIST_HEIGHT = TerminalMenu.ROWS * 18;
	private static final int BAR_X = LEFT + LIST_WIDTH + 4;
	private static final int BAR_WIDTH = 14;
	private static final int THUMB = 15;
	private static final int HIGHLIGHT = 0x80FFFFFF;
	private static final int HINT = 0xFF404040;
	private static final int FADED = 0x908B8B8B;

	private static boolean byName;
	private static String lastSearch = "";

	public record Entry(ItemVariant variant, ItemStack stack, long amount) {
	}

	private List<Entry> entries = List.of();
	private int version = -1;
	private int scroll;
	private boolean scrolling;
	private boolean pressedInList;
	private EditBox search;

	public TerminalScreen(TerminalMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, BAR_X + BAR_WIDTH + 7, TerminalMenu.INVENTORY_Y + 82);
		inventoryLabelY = TerminalMenu.INVENTORY_Y - 11;
	}

	@Override
	protected void init() {
		super.init();
		search = new EditBox(font, leftPos + 106, topPos + 4, 100, 13, Component.translatable(TEXT + "search"));
		search.setHint(Component.translatable(TEXT + "search").withStyle(ChatFormatting.DARK_GRAY));
		search.setTooltip(Tooltip.create(Component.translatable(TEXT + "search_tooltip")));
		search.setValue(lastSearch);
		search.setResponder(text -> {
			lastSearch = text;
			scroll = 0;
			arrange(true);
		});
		addRenderableWidget(search);
		addRenderableWidget(Button.builder(order(), button -> {
			byName = !byName;
			button.setMessage(order());
			arrange(true);
		}).bounds(leftPos + 210, topPos + 4, 50, 13).build());
		addRenderableWidget(Button.builder(Component.literal("x"), button -> send(Action.CLEAR_GRID, ItemVariant.blank()))
			.bounds(leftPos + TerminalMenu.GRID_X + 43, topPos + TerminalMenu.GRID_Y + 64, 13, 13)
			.tooltip(Tooltip.create(Component.translatable(TEXT + "clear"))).build());
		arrange(true);
	}

	private static Component order() {
		return Component.translatable(TEXT + (byName ? "by_name" : "by_amount"));
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		if (version != menu.version) {
			arrange(false);
		}
	}

	/** Items keep their places while the mouse is over them, so that nothing moves away from under a click. */
	private void arrange(boolean again) {
		version = menu.version;
		Map<ItemVariant, Integer> places = new HashMap<>();
		if (!again && pointed(minecraft.mouseHandler.getScaledXPos(minecraft.getWindow()), minecraft.mouseHandler.getScaledYPos(minecraft.getWindow()))) {
			for (Entry entry : entries) {
				places.put(entry.variant, places.size());
			}
		}
		Comparator<Entry> name = Comparator.comparing(entry -> entry.stack.getHoverName().getString(), String.CASE_INSENSITIVE_ORDER);
		Comparator<Entry> order = byName ? name : Comparator.comparingLong(Entry::amount).reversed().thenComparing(name);
		List<Entry> found = new ArrayList<>();
		menu.contents.forEach((variant, amount) -> {
			ItemStack stack = variant.toStack();
			if (matches(stack)) {
				found.add(new Entry(variant, stack, amount));
			}
		});
		// what is not stored but can be made comes last
		for (ItemVariant variant : menu.craftable) {
			ItemStack stack = variant.toStack();
			if (!menu.contents.containsKey(variant) && matches(stack)) {
				found.add(new Entry(variant, stack, 0));
			}
		}
		found.sort(Comparator.<Entry>comparingInt(entry -> places.getOrDefault(entry.variant, Integer.MAX_VALUE))
			.thenComparing(entry -> entry.amount == 0).thenComparing(order));
		entries = found;
		scroll(0);
	}

	/** Every word has to be in the name; {@code @} in front of a word asks for the mod. */
	private static boolean matches(ItemStack stack) {
		String name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
		for (String word : lastSearch.toLowerCase(Locale.ROOT).split(" ")) {
			if (word.startsWith("@") ? !id.getNamespace().contains(word.substring(1)) : !name.contains(word) && !id.getPath().contains(word)) {
				return false;
			}
		}
		return true;
	}

	private int lastRow() {
		return Math.max(0, (entries.size() + TerminalMenu.COLUMNS - 1) / TerminalMenu.COLUMNS - TerminalMenu.ROWS);
	}

	private void scroll(int rows) {
		scroll = Math.clamp(scroll + rows, 0, lastRow());
	}

	private boolean pointed(double mouseX, double mouseY) {
		return isHovering(LEFT, TerminalMenu.LIST_Y, LIST_WIDTH, LIST_HEIGHT, mouseX, mouseY);
	}

	/** The stored item under the mouse. */
	public @Nullable Entry entry(double mouseX, double mouseY) {
		if (!pointed(mouseX, mouseY)) {
			return null;
		}
		int column = (int) Math.clamp((mouseX - leftPos - LEFT) / 18, 0, TerminalMenu.COLUMNS - 1);
		int row = (int) Math.clamp((mouseY - topPos - TerminalMenu.LIST_Y) / 18, 0, TerminalMenu.ROWS - 1);
		int index = (scroll + row) * TerminalMenu.COLUMNS + column;
		return index < entries.size() ? entries.get(index) : null;
	}

	/** Where {@link #entry} is, for the recipe viewers. */
	public Rect2i area(double mouseX, double mouseY) {
		int x = leftPos + LEFT;
		int y = topPos + TerminalMenu.LIST_Y;
		return new Rect2i(x + (int) (mouseX - x) / 18 * 18, y + (int) (mouseY - y) / 18 * 18, 18, 18);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics) {
		int mouseX = graphics.mouseX();
		int mouseY = graphics.mouseY();
		super.extractBackground(graphics);
		Panels.panel(graphics, leftPos, topPos, imageWidth, imageHeight);
		for (Slot slot : menu.slots) {
			if (slot.index == TerminalMenu.RESULT) {
				Panels.sunken(graphics, leftPos + slot.x - 5, topPos + slot.y - 5, 26, 26);
			} else {
				Panels.slot(graphics, leftPos + slot.x - 1, topPos + slot.y - 1);
			}
		}
		Entry pointed = entry(mouseX, mouseY);
		for (int i = 0; i < TerminalMenu.ROWS * TerminalMenu.COLUMNS; i++) {
			int x = leftPos + LEFT + i % TerminalMenu.COLUMNS * 18;
			int y = topPos + TerminalMenu.LIST_Y + i / TerminalMenu.COLUMNS * 18;
			Panels.slot(graphics, x, y);
			int index = i + scroll * TerminalMenu.COLUMNS;
			if (index < entries.size()) {
				Entry entry = entries.get(index);
				graphics.item(entry.stack, x + 1, y + 1);
				if (entry.amount == 0) {
					graphics.fill(x + 1, y + 1, x + 17, y + 17, FADED);
					graphics.itemDecorations(font, entry.stack, x + 1, y + 1, "+");
				} else {
					graphics.itemDecorations(font, entry.stack, x + 1, y + 1, entry.amount == 1 ? null : amount(entry.amount));
				}
				if (entry == pointed) {
					graphics.fill(x + 1, y + 1, x + 17, y + 17, HIGHLIGHT);
				}
			}
		}
		Panels.sunken(graphics, leftPos + BAR_X, topPos + TerminalMenu.LIST_Y, BAR_WIDTH, LIST_HEIGHT);
		int thumb = lastRow() == 0 ? 0 : (LIST_HEIGHT - 2 - THUMB) * scroll / lastRow();
		graphics.blitSprite(GuiPipeline.TEXTURED, lastRow() == 0 ? SCROLLER_DISABLED : SCROLLER, leftPos + BAR_X + 1, topPos + TerminalMenu.LIST_Y + 1 + thumb, 12, THUMB);
	}

	/** At most three characters. */
	private static String amount(long amount) {
		if (amount < 1000) {
			return Long.toString(amount);
		}
		return amount < 100_000 ? amount / 1000 + "k" : amount < 1_000_000 ? "." + amount / 100_000 + "M" : amount / 1_000_000 + "M";
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics) {
		super.extractLabels(graphics);
		if (menu.jobs > 0) {
			graphics.text(font, Component.translatable(TEXT + "jobs", menu.jobs), LEFT + LIST_WIDTH - 40, TerminalMenu.INVENTORY_Y - 11, HINT, false);
		}
		if (menu.stores == 0) {
			graphics.textWithWordWrap(font, Component.translatable(TEXT + "alone"), LEFT + 20, TerminalMenu.LIST_Y + 40, LIST_WIDTH - 40, HINT, false);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);
		extractExtraTooltips(graphics, graphics.mouseX(), graphics.mouseY());
	}

	/** Tooltips of this screen's own areas, drawn after the rest. */
	private void extractExtraTooltips(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		Entry entry = entry(mouseX, mouseY);
		if (entry != null && menu.getCarried().isEmpty()) {
			List<Component> lines = new ArrayList<>(getTooltipFromItem(minecraft, entry.stack));
			lines.add(Component.translatable(TEXT + "stored", String.format(Locale.ROOT, "%,d", entry.amount)).withStyle(ChatFormatting.GRAY));
			if (menu.craftable.contains(entry.variant)) {
				lines.add(Component.translatable(TEXT + (entry.amount == 0 ? "craft_only" : "craft")).withStyle(ChatFormatting.GOLD));
			}
			graphics.setTooltipForNextFrame(font, lines, entry.stack.getTooltipImage(), mouseX, mouseY);
		}
	}

	private void send(Action action, ItemVariant variant) {
		ClientPlayNetworking.send(new Click(menu.containerId, action.ordinal(), variant));
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		boolean right = event.button() == InputConstants.MOUSE_BUTTON_RIGHT;
		if (right && search.isMouseOver(event.x(), event.y())) {
			search.setValue("");
		} else if (!search.isMouseOver(event.x(), event.y())) {
			search.setFocused(false);
			setFocused(null);
		}
		if (isHovering(BAR_X, TerminalMenu.LIST_Y, BAR_WIDTH, LIST_HEIGHT, event.x(), event.y())) {
			scrolling = true;
			drag(event.y());
			return true;
		}
		if (!pointed(event.x(), event.y()) || !right && event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
			return super.mouseClicked(event, doubleClick);
		}
		pressedInList = true;
		Entry entry = entry(event.x(), event.y());
		if (!menu.getCarried().isEmpty()) {
			send(right ? Action.PUT_ONE : Action.PUT_ALL, ItemVariant.blank());
		} else if (entry != null && menu.craftable.contains(entry.variant) && (entry.amount == 0 || event.hasControlDown())) {
			send(event.hasShiftDown() ? Action.CRAFT_STACK : Action.CRAFT_ONE, entry.variant);
		} else if (entry != null) {
			send(event.hasShiftDown() ? Action.MOVE_STACK : right ? Action.TAKE_HALF : Action.TAKE_STACK, entry.variant);
		}
		return true;
	}

	private void drag(double mouseY) {
		double at = (mouseY - topPos - TerminalMenu.LIST_Y - THUMB / 2.0) / (LIST_HEIGHT - THUMB);
		scroll = (int) Math.round(Math.clamp(at, 0.0, 1.0) * lastRow());
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (scrolling) {
			drag(event.y());
			return true;
		}
		return pressedInList || super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (scrolling || pressedInList) {
			scrolling = false;
			pressedInList = false;
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		if (isHovering(0, 0, imageWidth, TerminalMenu.LIST_Y + LIST_HEIGHT, x, y)) {
			scroll(-(int) Math.signum(scrollY));
			return true;
		}
		return super.mouseScrolled(x, y, scrollX, scrollY);
	}

	/** While something is being typed, no key does anything else. */
	@Override
	public boolean keyPressed(KeyEvent event) {
		if (search.isFocused() && !event.isEscape()) {
			search.keyPressed(event);
			return true;
		}
		return super.keyPressed(event);
	}
}

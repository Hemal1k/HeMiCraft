package dev.hemicraft.client.guide;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hemicraft.HeMiCraft;
import dev.hemicraft.client.screen.Panels;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The recipe part of the manual: items and a search field on the left, how to make or use the chosen one on the right. */
public final class RecipeScreen extends Screen {
	public static final String TITLE = "guide.hemicraft.recipes";
	public static final String USES = "guide.hemicraft.uses";
	public static final String SEARCH = "guide.hemicraft.search";
	public static final String NONE = "guide.hemicraft.no_recipe";
	public static final String HINT = "guide.hemicraft.recipe_hint";
	public static final String SECONDS = "guide.hemicraft.seconds";
	private static final int SLOT = 18;
	private static final int COLUMNS = 7;
	private static final int LIST_WIDTH = COLUMNS * SLOT;
	private static final int PAD = 8;
	private static String lastSearch = "";

	private record Choice(ItemStack item, boolean uses) {
	}

	/** A recipe laid out for the width of the page. */
	private record Shown(RecipeIndex.Entry entry, List<FormattedCharSequence> note, int height) {
	}

	private final Screen parent;
	private final Deque<Choice> history = new ArrayDeque<>();
	private final List<ItemStack> items = new ArrayList<>();
	private final List<Shown> shown = new ArrayList<>();
	private RecipeIndex index;
	private Choice choice;
	private Button recipes;
	private Button uses;
	private int left;
	private int top;
	private int panelWidth;
	private int panelHeight;
	private int listScroll;
	private int scroll;
	private ItemStack hovered = ItemStack.EMPTY;

	public RecipeScreen(Screen parent, ItemStack item) {
		this(parent, item, false);
	}

	public RecipeScreen(Screen parent, ItemStack item, boolean uses) {
		super(Component.translatable(TITLE));
		this.parent = parent;
		this.choice = new Choice(item, uses);
	}

	@Override
	protected void init() {
		if (index == null) {
			index = new RecipeIndex(minecraft);
		}
		panelWidth = Math.min(width - 20, 400);
		panelHeight = Math.min(height - 20, 240);
		left = (width - panelWidth) / 2;
		top = (height - panelHeight) / 2;
		EditBox search = new EditBox(font, left + PAD, top + PAD, LIST_WIDTH, 16, Component.translatable(SEARCH));
		search.setHint(Component.translatable(SEARCH).withStyle(ChatFormatting.DARK_GRAY));
		search.setValue(lastSearch);
		search.setResponder(this::search);
		addRenderableWidget(search);
		int right = left + panelWidth - PAD;
		addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, button -> back()).bounds(right - 40, top + PAD, 40, 16).build());
		recipes = addRenderableWidget(Button.builder(Component.translatable(TITLE), button -> show(new Choice(choice.item, false)))
			.bounds(contentLeft(), top + PAD + 22, 70, 16).build());
		uses = addRenderableWidget(Button.builder(Component.translatable(USES), button -> show(new Choice(choice.item, true)))
			.bounds(contentLeft() + 74, top + PAD + 22, 70, 16).build());
		search(lastSearch);
		layout();
	}

	/** The mod's items; with a search, anything whose name matches. */
	private void search(String text) {
		lastSearch = text;
		listScroll = 0;
		items.clear();
		String wanted = text.strip().toLowerCase(Locale.ROOT);
		for (Item item : BuiltInRegistries.ITEM) {
			ItemStack stack = new ItemStack(item);
			if (item != Items.AIR && (wanted.isEmpty() ? BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(HeMiCraft.MOD_ID)
					: stack.getHoverName().getString().toLowerCase(Locale.ROOT).contains(wanted))) {
				items.add(stack);
			}
		}
	}

	private void show(Choice next) {
		if (!choice.item.isEmpty()) {
			history.push(choice);
		}
		choice = next;
		layout();
	}

	/** To the item shown before, and from the first one back to the manual. */
	private void back() {
		if (history.isEmpty()) {
			onClose();
		} else {
			choice = history.pop();
			layout();
		}
	}

	private void layout() {
		scroll = 0;
		shown.clear();
		recipes.setVisible(!choice.item.isEmpty());
		uses.setVisible(!choice.item.isEmpty());
		recipes.active = choice.uses;
		uses.active = !choice.uses;
		if (choice.item.isEmpty()) {
			return;
		}
		for (RecipeIndex.Entry entry : index.find(choice.item, choice.uses)) {
			List<FormattedCharSequence> note = font.split(entry.note(), contentRight() - contentLeft());
			boolean text = entry.station().isEmpty();
			shown.add(new Shown(entry, note, (text ? 0 : 12 + entry.rows() * SLOT + 2) + note.size() * 10 + 8));
		}
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private int contentLeft() {
		return left + PAD + LIST_WIDTH + PAD + 4;
	}

	private int contentRight() {
		return left + panelWidth - PAD;
	}

	private int contentTop() {
		return top + PAD + 44;
	}

	private int bottom() {
		return top + panelHeight - PAD;
	}

	private int listTop() {
		return top + PAD + 20;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		int mouseX = graphics.mouseX();
		int mouseY = graphics.mouseY();
		hovered = ItemStack.EMPTY;
		Panels.panel(graphics, left - 7, top - 7, panelWidth + 14, panelHeight + 14);
		graphics.fill(left - 1, top - 1, left + panelWidth + 1, top + panelHeight + 1, GuideScreen.BORDER);
		graphics.fill(left, top, left + panelWidth, top + panelHeight, GuideScreen.PAPER);
		graphics.fill(contentLeft() - 6, top + PAD, contentLeft() - 5, bottom(), GuideScreen.BORDER);
		super.extractRenderState(graphics);

		graphics.enableScissor(left + PAD, listTop(), left + PAD + LIST_WIDTH, bottom());
		for (int i = 0; i < items.size(); i++) {
			int y = listTop() + i / COLUMNS * SLOT - listScroll;
			if (y > listTop() - SLOT && y < bottom()) {
				slot(graphics, List.of(items.get(i)), left + PAD + i % COLUMNS * SLOT, y, mouseX, mouseY, listTop(), false);
			}
		}
		graphics.disableScissor();

		if (choice.item.isEmpty()) {
			int y = contentTop();
			for (FormattedCharSequence line : font.split(Component.translatable(HINT), contentRight() - contentLeft())) {
				graphics.text(font, line, contentLeft(), y, GuideScreen.TEXT, false);
				y += 10;
			}
		} else {
			graphics.item(choice.item, contentLeft(), top + PAD);
			graphics.text(font, font.substrByWidth(choice.item.getHoverName(), contentRight() - contentLeft() - 64).getString(Integer.MAX_VALUE), contentLeft() + 20,
				top + PAD + 4, GuideScreen.TEXT, false);
			graphics.enableScissor(contentLeft(), contentTop(), contentRight(), bottom());
			int y = contentTop() - scroll;
			if (shown.isEmpty()) {
				graphics.text(font, Component.translatable(NONE), contentLeft(), y, GuideScreen.TEXT, false);
			}
			for (Shown recipe : shown) {
				if (y + recipe.height > contentTop() && y < bottom()) {
					recipe(graphics, recipe, y, mouseX, mouseY);
				}
				y += recipe.height;
			}
			graphics.disableScissor();
		}
		if (!hovered.isEmpty()) {
			graphics.setTooltipForNextFrame(font, hovered, mouseX, mouseY);
		}
	}

	private void recipe(GuiGraphicsExtractor graphics, Shown recipe, int y, int mouseX, int mouseY) {
		RecipeIndex.Entry entry = recipe.entry;
		if (!entry.station().isEmpty()) {
			graphics.text(font, entry.title(), contentLeft(), y, GuideScreen.CHAPTER, false);
			y += 12;
			int x = contentLeft();
			int columns = Math.min(entry.columns(), Math.max(1, entry.inputs().size()));
			for (int i = 0; i < entry.inputs().size(); i++) {
				slot(graphics, entry.inputs().get(i), x + i % columns * SLOT, y + i / columns * SLOT, mouseX, mouseY, contentTop(), true);
			}
			int middle = y + (entry.rows() - 1) * SLOT / 2;
			x += columns * SLOT + 6;
			slot(graphics, List.of(entry.station()), x, middle, mouseX, mouseY, contentTop(), false);
			x += SLOT + 2;
			graphics.text(font, "→", x, middle + 5, GuideScreen.TEXT, false);
			x += 12;
			for (int i = 0; i < entry.outputs().size(); i++) {
				slot(graphics, entry.outputs().get(i), x, (entry.outputs().size() == 1 ? middle : y) + i * SLOT, mouseX, mouseY, contentTop(), true);
			}
			y += entry.rows() * SLOT + 2;
		}
		for (FormattedCharSequence line : recipe.note) {
			graphics.text(font, line, contentLeft(), y, GuideScreen.TEXT, false);
			y += 10;
		}
	}

	private void slot(GuiGraphicsExtractor graphics, List<ItemStack> stacks, int x, int y, int mouseX, int mouseY, int clip, boolean frame) {
		if (frame) {
			graphics.fill(x, y, x + SLOT - 1, y + SLOT - 1, GuideScreen.PAPER_DARK);
		}
		if (stacks.isEmpty()) {
			return;
		}
		ItemStack stack = stacks.get((int) (Util.getMillis() / 1000 % stacks.size()));
		graphics.item(stack, x, y);
		graphics.itemDecorations(font, stack, x, y);
		if (mouseX >= x && mouseX < x + SLOT && mouseY >= y && mouseY < y + SLOT && mouseY >= clip && mouseY < bottom()) {
			hovered = stack;
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) {
			return true;
		}
		if (hovered.isEmpty()) {
			return false;
		}
		show(new Choice(hovered.copyWithCount(1), event.button() == InputConstants.MOUSE_BUTTON_RIGHT));
		return true;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (mouseX < contentLeft() - 6) {
			int rows = (items.size() + COLUMNS - 1) / COLUMNS;
			listScroll = Math.clamp(listScroll - (int) (scrollY * SLOT), 0, Math.max(0, rows * SLOT - (bottom() - listTop())));
		} else {
			int height = shown.stream().mapToInt(Shown::height).sum();
			scroll = Math.clamp(scroll - (int) (scrollY * SLOT), 0, Math.max(0, height - (bottom() - contentTop())));
		}
		return true;
	}
}

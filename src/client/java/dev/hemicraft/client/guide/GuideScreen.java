package dev.hemicraft.client.guide;

import dev.hemicraft.client.screen.Panels;
import dev.hemicraft.guide.GuideContent;
import dev.hemicraft.guide.GuideMarkdown;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/** The Engineer's Manual (ADR-0029): chapters and pages on the left, the selected page on the right. */
public class GuideScreen extends Screen {
	static final int PAPER = 0xFFF3EAD3;
	static final int PAPER_DARK = 0xFFE4D6B4;
	static final int BORDER = 0xFF5A4630;
	static final int TEXT = 0xFF2A2218;
	static final int CHAPTER = 0xFF8A5A00;
	private static final int SELECTED = 0x40806040;
	private static final int ROW = 18;
	private static final int LIST_WIDTH = 130;
	private static final int PAD = 8;

	/** The page open last time, so the manual reopens where the player left it. */
	private static String lastPage = "";

	private final List<GuideMarkdown.Page> pages = new ArrayList<>();
	private final List<ListRow> rows = new ArrayList<>();
	private final List<Line> lines = new ArrayList<>();
	private GuideMarkdown.Page page;
	private int left;
	private int top;
	private int panelWidth;
	private int panelHeight;
	private int listScroll;
	private int contentScroll;
	private int contentHeight;
	private ItemStack hovered = ItemStack.EMPTY;

	/** A chapter heading (page null) or a page entry in the list. */
	private record ListRow(Component label, GuideMarkdown.Page page, ItemStack icon) {
	}

	/** A laid-out line of the page: text, or a row of item icons. */
	private record Line(FormattedCharSequence text, int color, int indent, List<ItemStack> items, int height) {
	}

	public GuideScreen() {
		super(Component.translatable(GuideContent.TITLE));
	}

	@Override
	protected void init() {
		pages.clear();
		pages.addAll(GuideBook.load(minecraft.getResourceManager(), minecraft.getLanguageManager().getSelected()));
		panelWidth = Math.min(width - 20, 400);
		panelHeight = Math.min(height - 20, 240);
		left = (width - panelWidth) / 2;
		top = (height - panelHeight) / 2;
		addRenderableWidget(Button.builder(Component.translatable(RecipeScreen.TITLE), button -> openRecipes(ItemStack.EMPTY))
			.bounds(listLeft(), top + PAD - 4, LIST_WIDTH, 16).build());
		rows.clear();
		String chapter = null;
		for (GuideMarkdown.Page p : pages) {
			if (!p.category().equals(chapter)) {
				chapter = p.category();
				rows.add(new ListRow(Component.translatable(GuideContent.CATEGORY_PREFIX + chapter).withStyle(ChatFormatting.BOLD), null,
					ItemStack.EMPTY));
			}
			rows.add(new ListRow(Component.literal(p.title()), p, item(p.icon())));
		}
		GuideMarkdown.Page open = pages.stream().filter(p -> p.id().equals(lastPage)).findFirst()
			.orElse(pages.isEmpty() ? null : pages.getFirst());
		select(open);
	}

	private void openRecipes(ItemStack item) {
		minecraft.gui.setScreen(new RecipeScreen(this, item));
	}

	public Optional<GuideMarkdown.Page> page() {
		return Optional.ofNullable(page);
	}

	public void select(GuideMarkdown.Page selected) {
		page = selected;
		contentScroll = 0;
		lines.clear();
		contentHeight = 0;
		if (page == null) {
			return;
		}
		lastPage = page.id();
		int wrap = contentRight() - contentLeft();
		for (GuideMarkdown.Block block : page.blocks()) {
			switch (block) {
				case GuideMarkdown.Heading heading -> {
					addSpacer(4);
					addText(Component.literal(heading.text()).withStyle(ChatFormatting.BOLD, ChatFormatting.UNDERLINE), CHAPTER, 0, wrap);
					addSpacer(2);
				}
				case GuideMarkdown.Paragraph paragraph -> {
					addText(styled(paragraph.text()), TEXT, 0, wrap);
					addSpacer(4);
				}
				case GuideMarkdown.Bullet bullet -> addBullet(bullet.text(), wrap);
				case GuideMarkdown.Items items -> {
					List<ItemStack> stacks = items.ids().stream().map(GuideScreen::item).filter(s -> !s.isEmpty()).toList();
					lines.add(new Line(null, 0, 0, stacks, ROW + 2));
					contentHeight += ROW + 2;
				}
			}
		}
	}

	private void addBullet(String text, int wrap) {
		List<FormattedCharSequence> split = font.split(styled(text), wrap - 10);
		for (int i = 0; i < split.size(); i++) {
			FormattedCharSequence seq = i == 0
				? FormattedCharSequence.composite(Component.literal("• ").getVisualOrderText(), split.get(i))
				: split.get(i);
			lines.add(new Line(seq, TEXT, i == 0 ? 0 : 10, List.of(), font.lineHeight + 1));
			contentHeight += font.lineHeight + 1;
		}
	}

	private void addText(Component text, int color, int indent, int wrap) {
		for (FormattedCharSequence seq : font.split(text, wrap - indent)) {
			lines.add(new Line(seq, color, indent, List.of(), font.lineHeight + 1));
			contentHeight += font.lineHeight + 1;
		}
	}

	private void addSpacer(int height) {
		lines.add(new Line(null, 0, 0, List.of(), height));
		contentHeight += height;
	}

	private static Component styled(String text) {
		MutableComponent out = Component.empty();
		for (GuideMarkdown.Span span : GuideMarkdown.spans(text)) {
			out.append(span.bold() ? Component.literal(span.text()).withStyle(ChatFormatting.BOLD) : Component.literal(span.text()));
		}
		return out;
	}

	private static ItemStack item(String id) {
		Identifier parsed = Identifier.tryParse(id);
		if (parsed == null) {
			return ItemStack.EMPTY;
		}
		return BuiltInRegistries.ITEM.getOptional(parsed).map(ItemStack::new).orElse(ItemStack.EMPTY);
	}

	private int listLeft() {
		return left + PAD;
	}

	private int listTop() {
		return top + PAD + 14;
	}

	private int listBottom() {
		return top + panelHeight - PAD;
	}

	private int contentLeft() {
		return left + PAD + LIST_WIDTH + PAD + 4;
	}

	private int contentRight() {
		return left + panelWidth - PAD - 4;
	}

	private int contentTop() {
		return top + PAD + 26;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		int mouseX = graphics.mouseX();
		int mouseY = graphics.mouseY();
		Panels.panel(graphics, left - 7, top - 7, panelWidth + 14, panelHeight + 14);
		graphics.fill(left - 1, top - 1, left + panelWidth + 1, top + panelHeight + 1, BORDER);
		graphics.fill(left, top, left + panelWidth, top + panelHeight, PAPER);
		graphics.fill(left + PAD + LIST_WIDTH + PAD / 2, top + PAD, left + PAD + LIST_WIDTH + PAD / 2 + 1, top + panelHeight - PAD, BORDER);
		super.extractRenderState(graphics);
		extractList(graphics, mouseX, mouseY);
		extractPage(graphics, mouseX, mouseY);
	}

	private void extractList(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		graphics.enableScissor(listLeft(), listTop(), listLeft() + LIST_WIDTH, listBottom());
		int y = listTop() - listScroll;
		for (ListRow row : rows) {
			if (row.page() == null) {
				graphics.text(font, row.label(), listLeft(), y + 5, CHAPTER, false);
			} else {
				boolean hovered = mouseX >= listLeft() && mouseX < listLeft() + LIST_WIDTH && mouseY >= y && mouseY < y + ROW
					&& mouseY >= listTop() && mouseY < listBottom();
				if (row.page() == page || hovered) {
					graphics.fill(listLeft(), y, listLeft() + LIST_WIDTH, y + ROW, row.page() == page ? SELECTED : PAPER_DARK);
				}
				if (!row.icon().isEmpty()) {
					graphics.item(row.icon(), listLeft() + 1, y + 1);
				}
				graphics.text(font, font.substrByWidth(row.label(), LIST_WIDTH - 22).getString(Integer.MAX_VALUE), listLeft() + 20, y + 5, TEXT, false);
			}
			y += ROW;
		}
		graphics.disableScissor();
	}

	private void extractPage(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		if (page == null) {
			return;
		}
		ItemStack icon = item(page.icon());
		int x = contentLeft();
		if (!icon.isEmpty()) {
			graphics.item(icon, x, top + PAD - 2);
			x += 20;
		}
		graphics.text(font, Component.literal(page.title()).withStyle(ChatFormatting.BOLD), x, top + PAD + 2, TEXT, false);
		int bottom = top + panelHeight - PAD;
		graphics.enableScissor(contentLeft(), contentTop(), contentRight(), bottom);
		int y = contentTop() - contentScroll;
		hovered = ItemStack.EMPTY;
		for (Line line : lines) {
			if (y + line.height() >= contentTop() && y <= bottom) {
				if (line.text() != null) {
					graphics.text(font, line.text(), contentLeft() + line.indent(), y, line.color(), false);
				}
				int ix = contentLeft();
				for (ItemStack stack : line.items()) {
					graphics.item(stack, ix, y + 1);
					if (mouseX >= ix && mouseX < ix + 16 && mouseY >= y + 1 && mouseY < y + 17 && mouseY >= contentTop() && mouseY < bottom) {
						hovered = stack;
					}
					ix += ROW;
				}
			}
			y += line.height();
		}
		graphics.disableScissor();
		if (!hovered.isEmpty()) {
			graphics.setTooltipForNextFrame(font, List.of(hovered.getHoverName()), Optional.empty(), mouseX, mouseY);
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.x() >= listLeft() && event.x() < listLeft() + LIST_WIDTH && event.y() >= listTop() && event.y() < listBottom()) {
			int index = (int) ((event.y() - listTop() + listScroll) / ROW);
			if (index >= 0 && index < rows.size() && rows.get(index).page() != null) {
				select(rows.get(index).page());
				return true;
			}
		}
		if (!hovered.isEmpty()) {
			openRecipes(hovered);
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (mouseX < contentLeft() - PAD) {
			int max = Math.max(0, rows.size() * ROW - (listBottom() - listTop()));
			listScroll = Math.clamp(listScroll - (int) (scrollY * ROW), 0, max);
		} else {
			int max = Math.max(0, contentHeight - (top + panelHeight - PAD - contentTop()));
			contentScroll = Math.clamp(contentScroll - (int) (scrollY * 12), 0, max);
		}
		return true;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}

package dev.hemicraft.guide;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.hemicraft.guide.GuideMarkdown.Bullet;
import dev.hemicraft.guide.GuideMarkdown.Heading;
import dev.hemicraft.guide.GuideMarkdown.Items;
import dev.hemicraft.guide.GuideMarkdown.Page;
import dev.hemicraft.guide.GuideMarkdown.Paragraph;
import dev.hemicraft.guide.GuideMarkdown.Span;
import java.util.List;
import org.junit.jupiter.api.Test;

final class GuideMarkdownTest {
	@Test
	void parsesFrontMatterAndBlocks() {
		Page page = GuideMarkdown.parse("macerator", """
			---
			title: Macerator
			category: machines
			icon: hemicraft:macerator
			order: 10
			---
			# Use
			Grinds ores
			into dusts.

			- doubles ore
			- 2 EU/t
			!items minecraft:iron_ore  hemicraft:iron_dust
			Last line.
			""");
		assertEquals("Macerator", page.title());
		assertEquals("machines", page.category());
		assertEquals("hemicraft:macerator", page.icon());
		assertEquals(10, page.order());
		assertEquals(List.of(new Heading("Use"), new Paragraph("Grinds ores into dusts."), new Bullet("doubles ore"),
			new Bullet("2 EU/t"), new Items(List.of("minecraft:iron_ore", "hemicraft:iron_dust")), new Paragraph("Last line.")),
			page.blocks());
	}

	@Test
	void defaultsWithoutFrontMatter() {
		Page page = GuideMarkdown.parse("plain", "Just text.\r\n");
		assertEquals("plain", page.title());
		assertEquals("basics", page.category());
		assertEquals(100, page.order());
		assertEquals(List.of(new Paragraph("Just text.")), page.blocks());
	}

	@Test
	void boldSpans() {
		assertEquals(List.of(new Span("Use a ", false), new Span("wrench", true), new Span(" here.", false)),
			GuideMarkdown.spans("Use a **wrench** here."));
		assertEquals(List.of(new Span("all bold", true)), GuideMarkdown.spans("**all bold**"));
	}
	@Test
	void indentedLineContinuesBullet() {
		Page page = GuideMarkdown.parse("wrap", "- first part\n  second part\nAfter.\n");
		assertEquals(List.of(new GuideMarkdown.Bullet("first part second part"), new Paragraph("After.")), page.blocks());
	}
}

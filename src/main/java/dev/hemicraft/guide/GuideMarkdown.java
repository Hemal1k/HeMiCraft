package dev.hemicraft.guide;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Parser of guide pages (ADR-0029): a small Markdown subset shared by the in-game manual and the wiki export.
 *
 * <pre>
 * ---
 * title: Macerator
 * category: machines
 * icon: hemicraft:macerator
 * order: 10
 * ---
 * # Heading
 * Paragraph lines are joined until a blank line. **Bold** works inside text.
 * - bullet
 * !items hemicraft:macerator minecraft:iron_ore
 * </pre>
 */
public final class GuideMarkdown {
	private GuideMarkdown() {
	}

	public record Page(String id, String title, String category, String icon, int order, List<Block> blocks) {
	}

	public sealed interface Block permits Heading, Paragraph, Bullet, Items {
	}

	public record Heading(String text) implements Block {
	}

	public record Paragraph(String text) implements Block {
	}

	public record Bullet(String text) implements Block {
	}

	/** A row of item icons (item ids). */
	public record Items(List<String> ids) implements Block {
	}

	/** A run of text that is bold or not. */
	public record Span(String text, boolean bold) {
	}

	public static Page parse(String id, String source) {
		List<String> lines = source.replace("\r", "").lines().toList();
		Map<String, String> meta = new HashMap<>();
		int start = 0;
		if (!lines.isEmpty() && lines.getFirst().strip().equals("---")) {
			for (int i = 1; i < lines.size(); i++) {
				String line = lines.get(i).strip();
				if (line.equals("---")) {
					start = i + 1;
					break;
				}
				int colon = line.indexOf(':');
				if (colon > 0) {
					meta.put(line.substring(0, colon).strip(), line.substring(colon + 1).strip());
				}
			}
		}
		List<Block> blocks = new ArrayList<>();
		StringBuilder paragraph = new StringBuilder();
		for (String raw : lines.subList(start, lines.size())) {
			String line = raw.strip();
			if (line.isEmpty() || line.startsWith("#") || line.startsWith("- ") || line.startsWith("!items")) {
				flush(paragraph, blocks);
			}
			if (line.isEmpty()) {
				continue;
			}
			if (Character.isWhitespace(raw.charAt(0)) && paragraph.isEmpty() && !blocks.isEmpty()
				&& blocks.getLast() instanceof Bullet bullet) {
				blocks.set(blocks.size() - 1, new Bullet(bullet.text() + " " + line));
			} else if (line.startsWith("#")) {
				blocks.add(new Heading(line.replaceFirst("^#+\\s*", "")));
			} else if (line.startsWith("- ")) {
				blocks.add(new Bullet(line.substring(2).strip()));
			} else if (line.startsWith("!items")) {
				blocks.add(new Items(List.of(line.substring("!items".length()).strip().split("\\s+"))));
			} else {
				if (!paragraph.isEmpty()) {
					paragraph.append(' ');
				}
				paragraph.append(line);
			}
		}
		flush(paragraph, blocks);
		int order;
		try {
			order = Integer.parseInt(meta.getOrDefault("order", "100"));
		} catch (NumberFormatException e) {
			order = 100;
		}
		return new Page(id, meta.getOrDefault("title", id), meta.getOrDefault("category", "basics"), meta.getOrDefault("icon", ""),
			order, List.copyOf(blocks));
	}

	private static void flush(StringBuilder paragraph, List<Block> blocks) {
		if (!paragraph.isEmpty()) {
			blocks.add(new Paragraph(paragraph.toString()));
			paragraph.setLength(0);
		}
	}

	/** Splits text at {@code **} markers into plain and bold runs. */
	public static List<Span> spans(String text) {
		List<Span> spans = new ArrayList<>();
		String[] parts = text.split("\\*\\*", -1);
		for (int i = 0; i < parts.length; i++) {
			if (!parts[i].isEmpty()) {
				spans.add(new Span(parts[i], i % 2 == 1));
			}
		}
		return spans;
	}
}

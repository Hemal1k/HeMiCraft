package dev.hemicraft.client.guide;

import dev.hemicraft.HeMiCraft;
import dev.hemicraft.guide.GuideContent;
import dev.hemicraft.guide.GuideMarkdown;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * Loads the manual pages from {@code assets/hemicraft/guide/<language>/*.md} (ADR-0029). Pages missing in the
 * selected language fall back to English; resource packs can replace or add pages.
 */
public final class GuideBook {
	public static final String FALLBACK = "en_us";

	private GuideBook() {
	}

	public static List<GuideMarkdown.Page> load(ResourceManager resources, String language) {
		Map<String, GuideMarkdown.Page> pages = new LinkedHashMap<>();
		read(resources, FALLBACK, pages);
		if (!language.equals(FALLBACK)) {
			read(resources, language, pages);
		}
		List<GuideMarkdown.Page> sorted = new ArrayList<>(pages.values());
		sorted.sort(Comparator.<GuideMarkdown.Page>comparingInt(p -> category(p.category())).thenComparingInt(GuideMarkdown.Page::order)
			.thenComparing(GuideMarkdown.Page::title));
		return sorted;
	}

	/** Position of a chapter; unknown chapters go last. */
	public static int category(String id) {
		int index = GuideContent.CATEGORIES.indexOf(id);
		return index < 0 ? GuideContent.CATEGORIES.size() : index;
	}

	private static void read(ResourceManager resources, String language, Map<String, GuideMarkdown.Page> pages) {
		String folder = "guide/" + language;
		Map<Identifier, Resource> found = resources.listResources(folder,
			id -> id.getNamespace().equals(HeMiCraft.MOD_ID) && id.getPath().endsWith(".md"));
		found.forEach((id, resource) -> {
			String name = id.getPath().substring(folder.length() + 1, id.getPath().length() - ".md".length());
			try (java.io.BufferedReader reader = resource.openAsReader()) {
				pages.put(name, GuideMarkdown.parse(name, reader.lines().collect(java.util.stream.Collectors.joining("\n"))));
			} catch (IOException e) {
				HeMiCraft.LOGGER.warn("Cannot read guide page {}", id, e);
			}
		});
	}
}

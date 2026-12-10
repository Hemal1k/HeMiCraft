package dev.hemicraft.redstone.part;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.world.item.Item;
import org.jspecify.annotations.Nullable;

/**
 * Kind of {@link Part}: its save id, factory and item. Types live in a plain map (no vanilla registry needed: parts
 * are only ever saved inside a part host, by id).
 */
public final class PartType {
	private static final Map<String, PartType> BY_ID = new LinkedHashMap<>();

	private final String id;
	private final Function<PartType, Part> factory;
	private final boolean centre;
	private @Nullable Item item;

	private PartType(String id, Function<PartType, Part> factory, boolean centre) {
		this.id = id;
		this.factory = factory;
		this.centre = centre;
	}

	public static PartType face(String id, Function<PartType, Part> factory) {
		return register(new PartType(id, factory, false));
	}

	public static PartType centre(String id, Function<PartType, Part> factory) {
		return register(new PartType(id, factory, true));
	}

	private static PartType register(PartType type) {
		if (BY_ID.putIfAbsent(type.id, type) != null) {
			throw new IllegalStateException("Duplicate part type " + type.id);
		}
		return type;
	}

	public static @Nullable PartType byId(String id) {
		return BY_ID.get(id);
	}

	public static Collection<PartType> all() {
		return Collections.unmodifiableCollection(BY_ID.values());
	}

	public String id() {
		return id;
	}

	/** Whether the part sits in the centre slot instead of on a face. */
	public boolean centre() {
		return centre;
	}

	public Part create() {
		return factory.apply(this);
	}

	public Item item() {
		if (item == null) {
			throw new IllegalStateException("Part type " + id + " has no item");
		}
		return item;
	}

	void setItem(Item item) {
		this.item = item;
	}
}

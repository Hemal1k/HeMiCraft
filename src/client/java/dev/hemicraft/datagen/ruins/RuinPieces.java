package dev.hemicraft.datagen.ruins;

import dev.hemicraft.HeMiCraft;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongFunction;
import net.minecraft.resources.Identifier;

/** The pieces the large ruins are assembled from: streets and buildings of the lost town, passages and rooms of the laboratory. */
public final class RuinPieces {
	public static final int VARIANTS = 5;
	public static final String STREET = "town/street";
	/** Streets without crossings: crossings never touch each other. */
	static final String ROAD = "town/street_road";
	static final String STREET_END = "town/street_end";
	static final String LOT = "town/lot";
	static final String WORKS = "town/works";
	static final String PASSAGE = "lab/passage";
	static final String ROOM = "lab/room";
	static final String CAP = "lab/cap";

	/** What a pool offers when nothing from it fits or the structure is large enough. */
	private static final Map<String, String> FALLBACKS = Map.of(STREET, STREET_END, ROAD, STREET_END, WORKS, LOT, PASSAGE, CAP, ROOM, CAP);

	public record Piece(String pool, String name, int weight, LongFunction<Plan> plan) {
		public Identifier template(int variant) {
			return HeMiCraft.id("ruins/" + pool + "/" + name + "_" + variant);
		}

		Plan draw(int variant) {
			return plan.apply(name.hashCode() * 31L + variant * 7919L);
		}
	}

	private static final List<Piece> PIECES = List.of(
		new Piece(STREET, "houses", 5, seed -> TownPlans.street(seed, 24, false)),
		new Piece(STREET, "works", 4, seed -> TownPlans.street(seed, 35, true)),
		new Piece(STREET, "crossing", 3, TownPlans::crossing),
		new Piece(STREET_END, "end", 1, TownPlans::streetEnd),
		new Piece(LOT, "house", 5, TownPlans::house),
		new Piece(LOT, "flats", 3, TownPlans::flats),
		new Piece(LOT, "workshop", 3, TownPlans::workshop),
		new Piece(LOT, "water_tower", 1, TownPlans::waterTower),
		new Piece(LOT, "substation", 2, TownPlans::substation),
		new Piece(LOT, "yard", 2, TownPlans::yard),
		new Piece(WORKS, "factory", 2, TownPlans::factory),
		new Piece(WORKS, "power_plant", 2, TownPlans::powerPlant),
		new Piece(WORKS, "steelworks", 2, TownPlans::steelworks),
		new Piece(WORKS, "depot", 2, TownPlans::depot),
		new Piece(PASSAGE, "corridor", 4, LabPlans::corridor),
		new Piece(PASSAGE, "crossing", 4, LabPlans::crossing),
		new Piece(PASSAGE, "stairs", 2, LabPlans::stairs),
		new Piece(ROOM, "cells", 3, LabPlans::cells),
		new Piece(ROOM, "quarters", 3, LabPlans::quarters),
		new Piece(ROOM, "generators", 3, LabPlans::generators),
		new Piece(ROOM, "core", 2, LabPlans::core),
		new Piece(CAP, "cap", 1, LabPlans::cap));

	private RuinPieces() {
	}

	/** Pieces by pool. */
	public static Map<String, List<Piece>> pools() {
		Map<String, List<Piece>> pools = new LinkedHashMap<>();
		PIECES.forEach(piece -> pools.merge(piece.pool(), List.of(piece), (a, b) -> {
			List<Piece> both = new java.util.ArrayList<>(a);
			both.addAll(b);
			return both;
		}));
		pools.put(ROAD, pools.get(STREET).stream().filter(piece -> !piece.name().equals("crossing")).toList());
		return pools;
	}

	public static String fallback(String pool) {
		return FALLBACKS.get(pool);
	}
}

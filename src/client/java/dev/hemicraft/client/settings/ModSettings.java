package dev.hemicraft.client.settings;

import dev.hemicraft.client.ClientConfig;
import dev.hemicraft.client.map.MapSettings;
import dev.hemicraft.core.config.CommonConfig;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** The switches of the settings screen with their texts. Data generation writes the texts to the language file. */
public final class ModSettings {
	private static final String PREFIX = "option.hemicraft.";
	public static final String TITLE = PREFIX + "title";
	public static final String SIZE = PREFIX + "minimap_size";
	public static final String ZOOM = PREFIX + "minimap_zoom";
	public static final String OVERVOLTAGE = PREFIX + "overvoltage";
	public static final String POWER = PREFIX + "explosion_power";
	public static final String PIXELS = PREFIX + "pixels";

	/** @param server part of {@code common.json}: on a server its owner decides */
	public record Section(String id, String name, boolean server, List<Switch> switches) {
		public String key() {
			return PREFIX + "section." + id;
		}
	}

	public record Switch(String id, String name, String about, BooleanSupplier get, Consumer<Boolean> set) {
		public String key() {
			return PREFIX + id;
		}

		public String aboutKey() {
			return key() + ".about";
		}
	}

	public static final List<Section> SECTIONS = List.of(
		new Section("map", "Maps", false, List.of(
			new Switch("minimap", "Minimap", "A map in the corner of the screen.", () -> map().minimap, on -> map().minimap = on),
			new Switch("minimap_right", "Minimap on the Right", "The other upper corner of the screen.", () -> map().rightSide, on -> map().rightSide = on),
			new Switch("minimap_rotate", "Turning Minimap", "The map turns with you instead of keeping north up.", () -> map().rotate, on -> map().rotate = on),
			new Switch("minimap_radar", "Creatures on the Map", "Dots for players, animals and monsters.", () -> map().radar, on -> map().radar = on),
			new Switch("minimap_machines", "Machines on the Map", "Large machines and the areas of quarries.", () -> map().machines, on -> map().machines = on),
			new Switch("minimap_caves", "Cave Map", "Shows the tunnels around you when you are under a roof.", () -> map().caves, on -> map().caves = on),
			new Switch("waypoints", "Waypoints in the World", "Waypoints can be seen in the world, not only on the map.", () -> map().markers, on -> map().markers = on),
			new Switch("waypoint_distances", "All Waypoint Distances", "Name and distance of every waypoint in the world, not only the one you look at.",
				() -> map().allDistances, on -> map().allDistances = on),
			new Switch("minimap_waypoints", "Waypoints on the Minimap", "Waypoints on the minimap; those out of reach sit on its edge.",
				() -> map().minimapWaypoints, on -> map().minimapWaypoints = on),
			new Switch("minimap_coordinates", "Coordinates", "Your position below the minimap.", () -> map().coordinates, on -> map().coordinates = on),
			new Switch("minimap_biome", "Biome", "The biome you are in, below the minimap.", () -> map().biome, on -> map().biome = on),
			new Switch("death_marker", "Death Marker", "A waypoint where you last died.", () -> map().deathMarker, on -> map().deathMarker = on),
			new Switch("minimap_avatars", "Faces on the Minimap", "Faces of players and spawn egg icons of creatures instead of dots.",
				() -> map().avatars, on -> map().avatars = on),
			new Switch("map_grid", "Chunk Grid", "Lines between chunks on the world map.", () -> map().grid, on -> map().grid = on))),
		new Section("look", "Textures and Sounds", false, List.of(
			new Switch("machine_sounds", "Machine Sounds", "Working machines can be heard close by.",
				() -> ClientConfig.get().machineSounds, on -> ClientConfig.get().machineSounds = on),
			new Switch("textures", "Follow Resource Packs",
				"Textures made from those of the game are drawn anew from your resource packs, at their resolution. Reloads the resource packs.",
				() -> ClientConfig.get().regenerateTextures, on -> ClientConfig.get().regenerateTextures = on))),
		new Section("play", "Machines", true, List.of(
			new Switch("cable_burn", "Burning Cables", "Cables burn when more voltage flows through them than they can carry.",
				() -> common().energy.cableBurn, on -> common().energy.cableBurn = on),
			new Switch("engine_explode", "Exploding Engines", "Overheated engines explode instead of stopping.",
				() -> common().logistics.engineOverheatExplode, on -> common().logistics.engineOverheatExplode = on),
			new Switch("reactor_explode", "Exploding Reactors", "A meltdown explodes. Off: the reactor only destroys itself.",
				() -> common().nuclear.reactorExplosions, on -> common().nuclear.reactorExplosions = on),
			new Switch("reactor_heat", "Reactor Heat", "Hot reactors set fire to their surroundings, boil water and poison.",
				() -> common().nuclear.reactorHeatEffects, on -> common().nuclear.reactorHeatEffects = on),
			new Switch("quarry_chunks", "Quarries Load Chunks", "Quarries keep working when nobody is near.",
				() -> common().logistics.quarryChunkLoading, on -> common().logistics.quarryChunkLoading = on),
			new Switch("manual", "Manual for New Players", "New players find the Engineer's Manual in their inventory.",
				() -> common().gameplay.manualForNewPlayers, on -> common().gameplay.manualForNewPlayers = on))),
		new Section("world", "World (new chunks, after a restart of the game)", true, List.of(
			new Switch("classic_caves", "Classic Caves", "Tunnels as before Minecraft 1.18 instead of huge caverns.",
				() -> common().worldgen.classicCaves, on -> common().worldgen.classicCaves = on),
			new Switch("volcanoes", "Volcanoes", "Volcanoes as big as mountains.", () -> common().worldgen.volcanoes, on -> common().worldgen.volcanoes = on),
			new Switch("ruins", "Ruins", "Abandoned factories, oil rigs, wind stations, bunkers and lost towns.",
				() -> common().worldgen.ruins, on -> common().worldgen.ruins = on),
			new Switch("workshops", "Village Workshops", "An engineer's workshop in villages.",
				() -> common().worldgen.villageWorkshops, on -> common().worldgen.villageWorkshops = on),
			new Switch("mine_heads", "Mine Heads", "Towers with a shaft down to mineshafts.", () -> common().worldgen.mineHeads, on -> common().worldgen.mineHeads = on),
			new Switch("barrens", "Oil Barrens", "The driest savannas are oil barrens.", () -> common().worldgen.oilBarrens, on -> common().worldgen.oilBarrens = on),
			new Switch("wells", "Oil Wells", "Oil under deserts and seas.", () -> common().worldgen.oilWells, on -> common().worldgen.oilWells = on),
			new Switch("rubber", "Rubber Trees", "The only source of sticky resin in the wild.",
				() -> common().worldgen.rubberTrees, on -> common().worldgen.rubberTrees = on),
			new Switch("marble", "Marble", "Marble in the stone.", () -> common().worldgen.marble, on -> common().worldgen.marble = on),
			new Switch("marble_caves", "Marble Caves", "Underground rooms in a marble shell.",
				() -> common().worldgen.marbleCaves, on -> common().worldgen.marbleCaves = on),
			new Switch("tin", "Tin Ore", "Needed for batteries, cells and bronze.", () -> common().worldgen.tinOre, on -> common().worldgen.tinOre = on),
			new Switch("silver", "Silver Ore", "Needed for electrotine alloy.", () -> common().worldgen.silverOre, on -> common().worldgen.silverOre = on),
			new Switch("lead", "Lead Ore", "Needed for the reactor.", () -> common().worldgen.leadOre, on -> common().worldgen.leadOre = on),
			new Switch("uranium", "Uranium Ore", "Fuel of the reactor.", () -> common().worldgen.uraniumOre, on -> common().worldgen.uraniumOre = on),
			new Switch("electrotine", "Electrotine Ore", "A blue relative of redstone.", () -> common().worldgen.electrotineOre, on -> common().worldgen.electrotineOre = on),
			new Switch("ruby", "Ruby Ore", "A gemstone for energy crystals and machine parts.", () -> common().worldgen.rubyOre, on -> common().worldgen.rubyOre = on),
			new Switch("sapphire", "Sapphire Ore", "A gemstone for energy crystals and machine parts.", () -> common().worldgen.sapphireOre, on -> common().worldgen.sapphireOre = on),
			new Switch("peridot", "Peridot Ore", "A gemstone for energy crystals and machine parts.", () -> common().worldgen.peridotOre, on -> common().worldgen.peridotOre = on))));

	private ModSettings() {
	}

	private static MapSettings map() {
		return ClientConfig.get().map;
	}

	private static CommonConfig common() {
		return CommonConfig.get();
	}
}

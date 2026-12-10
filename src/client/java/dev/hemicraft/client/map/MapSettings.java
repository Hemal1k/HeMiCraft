package dev.hemicraft.client.map;

/** The {@code map} part of the client config. */
public final class MapSettings {
	public boolean minimap = true;
	/** Side of the minimap in GUI pixels. */
	public int size = 96;
	/** GUI pixels per block: 0.25 to 4. */
	public double zoom = 0.25;
	/** Turn the map with the player instead of keeping north up. */
	public boolean rotate;
	public boolean rightSide;
	/** Dots for players and creatures. */
	public boolean radar = true;
	/** Which of them: other players, monsters, animals and other peaceful creatures. */
	public boolean radarPlayers = true;
	public boolean radarHostile = true;
	public boolean radarPassive = true;
	/** The same dots on the world map. */
	public boolean radarOnMap = true;
	/** The time of day below the minimap. */
	public boolean clock;
	/** Chunks where slimes spawn, on the world map (single player only: it needs the seed). */
	public boolean slimeChunks;
	/** Waypoints shown in the world. */
	public boolean markers = true;
	/** Large machines and the areas of quarries. */
	public boolean machines = true;
	/** Switch to the cave map under a roof. */
	public boolean caves = true;
	/** Position below the minimap. */
	public boolean coordinates = true;
	/** Biome name below the minimap. */
	public boolean biome = true;
	/** Waypoint badges on the minimap. */
	public boolean minimapWaypoints = true;
	/** Mark the place of the last death. */
	public boolean deathMarker = true;
	/** Faces of players and spawn egg icons of creatures on the minimap instead of dots. */
	public boolean avatars;
	/** Chunk lines on the world map. */
	public boolean grid;
	/** Name and distance of every waypoint in the world, not only the one in the middle of the screen. */
	public boolean allDistances;

	/** The sizes the size button steps through. */
	static final int[] SIZES = {64, 96, 128, 160};

	void nextSize() {
		int next = SIZES[0];
		for (int candidate : SIZES) {
			if (candidate > size) {
				next = candidate;
				break;
			}
		}
		size = next;
	}

	void zoom(boolean in) {
		zoom = Math.clamp(in ? zoom * 2 : zoom / 2, 0.125, 4);
	}
}

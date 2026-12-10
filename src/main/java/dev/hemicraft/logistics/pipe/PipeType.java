package dev.hemicraft.logistics.pipe;


/**
 * Item pipe kinds (docs/design/content-list.md, "Logistics"; behaviour after BuildCraft's transport pipes, original
 * code). Since 3.0 they are named by what they do and made of IC2 materials (ADR-0065); the IDs keep the old materials. Speeds are in blocks per tick; every pipe moves an item's speed towards its target by {@code delta} once,
 * when the item reaches the pipe centre.
 */
public enum PipeType {
	/** Pulls items out of an adjacent inventory when powered with EU; never inserts into inventories. */
	WOODEN("wooden_pipe", "Extraction Pipe", Speed.NORMAL),
	/** Tin and bronze pipes do not join each other, so two lines can run side by side. */
	COBBLESTONE("cobblestone_pipe", "Tin Item Pipe", Speed.NORMAL),
	STONE("stone_pipe", "Bronze Item Pipe", Speed.NORMAL),
	/** Connects only to other pipes. */
	SANDSTONE("sandstone_pipe", "Insulated Item Pipe", Speed.NORMAL),
	/** One output side, cycled with the wrench. */
	IRON("iron_pipe", "Routing Pipe", Speed.NORMAL),
	/** Accelerates items. */
	GOLD("gold_pipe", "Fast Item Pipe", Speed.GOLD),
	/** Six filter rows, one per side. */
	DIAMOND("diamond_pipe", "Sorting Pipe", Speed.NORMAL),
	/** Extraction pipe that only extracts the items in its filter. */
	EMERALD("emerald_pipe", "Filtered Extraction Pipe", Speed.NORMAL),
	/** Sucks in dropped items next to its open sides. */
	OBSIDIAN("obsidian_pipe", "Collector Pipe", Speed.NORMAL),
	/** Destroys every item that reaches its centre. */
	VOID("void_pipe", "Void Pipe", Speed.NORMAL),
	/** Prefers inventories over further pipes. */
	CLAY("clay_pipe", "Insertion Pipe", Speed.NORMAL);

	/** Speed an extracted (or picked up) item starts with. */
	public static final float EXTRACT_SPEED = 0.08F;

	/** Target speed and change per pipe. */
	public enum Speed {
		NORMAL(0.03F, 0.008F),
		GOLD(0.25F, 0.07F);

		private final float target;
		private final float delta;

		Speed(float target, float delta) {
			this.target = target;
			this.delta = delta;
		}

		public float apply(float speed) {
			return speed < target ? Math.min(target, speed + delta) : Math.max(target, speed - delta);
		}
	}

	private final String id;
	private final String names;
	private final Speed speed;

	PipeType(String id, String names, Speed speed) {
		this.id = id;
		this.names = names;
		this.speed = speed;
	}

	public String id() {
		return id;
	}

	public String names() {
		return names;
	}

	public Speed speed() {
		return speed;
	}

	/**
	 * Fluid pipe flow in millibuckets per tick, or 0 when there is no fluid pipe of this material (BuildCraft-like
	 * values; the wooden pipe's number is its extraction rate).
	 */
	public int fluidRate() {
		return switch (this) {
			case WOODEN -> 25;
			case COBBLESTONE -> 10;
			case STONE, SANDSTONE -> 20;
			case IRON -> 40;
			case GOLD, DIAMOND, VOID -> 80;
			default -> 0;
		};
	}

	public String fluidId() {
		return id.replace("_pipe", "_fluid_pipe");
	}

	/** Names of the fluid pipes (ADR-0065: named by what they do, IDs unchanged). */
	public String fluidNames() {
		return switch (this) {
			case WOODEN -> "Fluid Extraction Pipe";
			case COBBLESTONE -> "Tin Fluid Pipe";
			case STONE -> "Bronze Fluid Pipe";
			case SANDSTONE -> "Insulated Fluid Pipe";
			case IRON -> "Fluid Routing Pipe";
			case GOLD -> "Fast Fluid Pipe";
			case DIAMOND -> "Fluid Sorting Pipe";
			case VOID -> "Fluid Void Pipe";
			default -> names.replace("Pipe", "Fluid Pipe");
		};
	}

	/** Wooden and emerald pipes pull items out of inventories and do not push into them. */
	public boolean extracts() {
		return this == WOODEN || this == EMERALD;
	}

	public boolean hasFilter() {
		return this == DIAMOND || this == EMERALD;
	}

	/** Filter slots: six rows of nine for diamond (one row per side, in {@code Direction} order), 27 for emerald (any listed item may be extracted). */
	public int filterSize() {
		return this == DIAMOND ? 54 : this == EMERALD ? 27 : 0;
	}

	/** Whether this pipe connects to an adjacent pipe of type {@code other}. */
	public boolean connectsToPipe(PipeType other) {
		if (extracts() && other.extracts()) {
			return false; // two extracting pipes would pull from each other
		}
		return !((this == COBBLESTONE && other == STONE) || (this == STONE && other == COBBLESTONE));
	}

	/** Whether this pipe connects to inventories (and, for extracting pipes, to energy). */
	public boolean connectsToBlocks() {
		return this != SANDSTONE;
	}
}

package dev.hemicraft.redstone.part;

import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * One part in a {@link PartHostBlockEntity}: a wire, gate or fixture on a block face, or the centre part. Parts are
 * plain data plus behaviour; the host owns the world interaction (sync, redstone, drops). A face part in slot
 * {@code f} lies against the neighbouring block in direction {@code Direction.values()[f]}.
 */
public abstract class Part {
	protected final PartType type;

	protected Part(PartType type) {
		this.type = type;
	}

	public PartType type() {
		return type;
	}

	/** Outline and picking shape in block-local coordinates. */
	public abstract VoxelShape shape(int slot);

	/** Collision shape; most parts are thin enough to walk through. */
	public VoxelShape collisionShape(int slot) {
		return net.minecraft.world.phys.shapes.Shapes.empty();
	}

	public ItemStack drop() {
		return new ItemStack(type.item());
	}

	public void save(ValueOutput output) {
	}

	public void load(ValueInput input) {
	}

	/** Weak redstone power sent out of the host through {@code side}. */
	public int weakSignal(PartHostBlockEntity host, int slot, Direction side) {
		return 0;
	}

	/** Strong redstone power sent out of the host through {@code side}. */
	public int strongSignal(PartHostBlockEntity host, int slot, Direction side) {
		return 0;
	}

	/** Light level this part emits (lamps). */
	public int lightLevel() {
		return 0;
	}

	/** Called on the server when a neighbour changed or the host's parts changed. */
	public void onNeighborChanged(PartHostBlockEntity host, int slot) {
	}

	/** Called from the host's scheduled tick on the server. */
	public void onScheduledTick(PartHostBlockEntity host, int slot) {
	}

	/** Called when a player uses an empty hand or a non-part item on this part; true if handled. */
	public boolean onUse(PartHostBlockEntity host, int slot, net.minecraft.world.entity.player.Player player, ItemStack stack) {
		return false;
	}

	/** Called on the server just before the part is put into a host by a player ({@code player} may be null). */
	public void onPlacedBy(int slot, net.minecraft.world.entity.player.@Nullable Player player) {
	}

	/** Game time this part wants its next {@link #onScheduledTick}, or -1. */
	public long nextTick() {
		return -1;
	}

	/**
	 * Whether a wire lying on the same face in the neighbouring space through {@code side} should draw an arm into this
	 * part (gates). It carries no signal through the wire net; the part reads and drives vanilla redstone.
	 */
	public boolean attachesWire(int slot, Direction side, boolean bundled) {
		return false;
	}

	/** Immutable snapshot for the client model, or null when this part draws nothing. */
	public abstract @Nullable Object renderState(int slot);
}

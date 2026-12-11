package dev.hemicraft.redstone.wire;

import dev.hemicraft.redstone.part.Part;
import dev.hemicraft.redstone.part.PartHostBlockEntity;
import dev.hemicraft.redstone.part.PartType;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import net.minecraft.util.CommonColors;

/**
 * A red alloy wire, insulated wire or bundled cable lying on a block face. The signal is solved per connected net by
 * {@link WireNetwork}; this class only holds the result and turns it into vanilla redstone.
 */
public class WirePart extends Part {
	public static final int CHANNELS = 16;
	private static final int RED_OFF = 0xFF6A1010;
	private static final int RED_ON = 0xFFFF3A28;
	private static final int BUNDLED_NEUTRAL = 0xFF3A3A3E;

	private final WireKind kind;
	private final @Nullable DyeColor color;
	/** Strength of a red alloy or insulated wire. */
	private int strength;
	/** Strength per channel of a bundled cable. */
	private final int[] channels = new int[CHANNELS];
	private int links;
	private int external;
	/** Sides with an arm into a gate (drawn only; the gate reads vanilla redstone). */
	private int attached;

	public WirePart(PartType type, WireKind kind, @Nullable DyeColor color) {
		super(type);
		this.kind = kind;
		this.color = color;
	}

	public WireKind kind() {
		return kind;
	}

	public @Nullable DyeColor color() {
		return color;
	}

	public int strength() {
		return strength;
	}

	public int channel(int channel) {
		return channels[channel];
	}

	public int links() {
		return links;
	}

	/** Sides drawn into a gate or other part that takes a wire (render only). */
	public int attached() {
		return attached;
	}

	/** Number of signal carriers in this wire: 16 for bundled cables, else 1. */
	public int nodes() {
		return kind == WireKind.BUNDLED ? CHANNELS : 1;
	}

	/** Project Red's link rules between wire families. */
	public boolean connectsTo(WirePart other) {
		return switch (kind) {
			case RED_ALLOY -> other.kind != WireKind.BUNDLED;
			case INSULATED -> other.kind == WireKind.RED_ALLOY || other.kind == WireKind.BUNDLED || other.color == color;
			case BUNDLED -> other.kind == WireKind.INSULATED
				|| other.kind == WireKind.BUNDLED && (color == null || other.color == null || color == other.color);
		};
	}

	/** Stores a solved result; true if anything visible or the redstone output changed. */
	boolean apply(int[] solved, int offset, int newLinks, int newExternal, int newAttached) {
		boolean changed = newLinks != links || newExternal != external || newAttached != attached;
		links = newLinks;
		external = newExternal;
		attached = newAttached;
		if (kind == WireKind.BUNDLED) {
			for (int c = 0; c < CHANNELS; c++) {
				changed |= channels[c] != solved[offset + c];
				channels[c] = solved[offset + c];
			}
		} else {
			changed |= strength != solved[offset];
			strength = solved[offset];
		}
		return changed;
	}

	/** External input of every node of this wire, read from vanilla redstone around it. Wires are muted meanwhile. */
	void readInputs(Level level, BlockPos pos, Direction face, int linkedSides, int[] input, int offset) {
		if (kind == WireKind.BUNDLED) {
			int[] bundled = BundledInput.read(level, pos, face, linkedSides);
			System.arraycopy(bundled, 0, input, offset, CHANNELS);
			return;
		}
		int best = 0;
		for (Direction side : Direction.values()) {
			if (kind == WireKind.INSULATED && (side.getAxis() == face.getAxis() || (linkedSides & 1 << side.ordinal()) != 0)) {
				continue;
			}
			best = Math.max(best, level.getSignal(pos.relative(side), side));
		}
		input[offset] = WireNet.fromVanilla(best);
	}

	@Override
	public VoxelShape shape(int slot) {
		return WireGeometry.shape(Direction.values()[slot], kind, links | attached, external);
	}

	@Override
	public int weakSignal(PartHostBlockEntity host, int slot, Direction side) {
		if (WireNetwork.muted() || strength == 0) {
			return 0;
		}
		return switch (kind) {
			case RED_ALLOY -> WireNet.toVanilla(strength);
			case INSULATED -> side.getAxis() != Direction.values()[slot].getAxis() && (links & 1 << side.ordinal()) == 0
				? WireNet.toVanilla(strength) : 0;
			case BUNDLED -> 0;
		};
	}

	@Override
	public int strongSignal(PartHostBlockEntity host, int slot, Direction side) {
		if (WireNetwork.muted() || kind != WireKind.RED_ALLOY || side.ordinal() != slot) {
			return 0;
		}
		return WireNet.toVanilla(strength);
	}

	@Override
	public void onNeighborChanged(PartHostBlockEntity host, int slot) {
		if (!WireNetwork.notifying() && host.getLevel() instanceof net.minecraft.server.level.ServerLevel level) {
			WireNetwork.solve(level, host, slot);
		}
	}

	@Override
	public void save(ValueOutput output) {
		output.putInt("links", links);
		output.putInt("external", external);
		output.putInt("attached", attached);
		if (kind == WireKind.BUNDLED) {
			output.putIntArray("channels", channels);
		} else {
			output.putInt("strength", strength);
		}
	}

	@Override
	public void load(ValueInput input) {
		links = input.getIntOr("links", 0);
		external = input.getIntOr("external", 0);
		attached = input.getIntOr("attached", 0);
		if (kind == WireKind.BUNDLED) {
			int[] saved = input.getIntArray("channels").orElse(new int[0]);
			Arrays.fill(channels, 0);
			System.arraycopy(saved, 0, channels, 0, Math.min(saved.length, CHANNELS));
		} else {
			strength = input.getIntOr("strength", 0);
		}
	}

	@Override
	public Object renderState(int slot) {
		int argb = switch (kind) {
			case RED_ALLOY -> strength > 0 ? RED_ON : RED_OFF;
			case INSULATED -> CommonColors.TEXTURE_TINT_COLORS.pick(color);
			case BUNDLED -> color == null ? BUNDLED_NEUTRAL : blend(CommonColors.TEXTURE_TINT_COLORS.pick(color), BUNDLED_NEUTRAL);
		};
		return new WireRender(slot, kind, argb, links | attached, external);
	}

	private static int blend(int a, int b) {
		int r = ((a >> 16 & 0xFF) * 3 + (b >> 16 & 0xFF) * 2) / 5;
		int g = ((a >> 8 & 0xFF) * 3 + (b >> 8 & 0xFF) * 2) / 5;
		int bl = ((a & 0xFF) * 3 + (b & 0xFF) * 2) / 5;
		return 0xFF000000 | r << 16 | g << 8 | bl;
	}
}

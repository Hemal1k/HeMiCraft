package dev.hemicraft.redstone.gate;

import dev.hemicraft.core.item.WrenchItem;
import dev.hemicraft.redstone.part.Part;
import dev.hemicraft.redstone.part.PartHostBlockEntity;
import dev.hemicraft.redstone.part.PartType;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A logic gate on a block face: a 2-pixel plate that reads vanilla redstone on its input sides and drives (weak and
 * strong, like a repeater) its output sides. Behaviour is in {@link GateLogic}; this class handles orientation,
 * timing through the host's scheduled tick, and the world.
 */
public class GatePart extends Part {
	public static final double HEIGHT = 2.0 / 16.0;
	/** {@code SIDES[slot][r]}: the world direction of relative side {@code r} at rotation 0, clockwise seen from above. */
	private static final Direction[][] SIDES = new Direction[6][4];
	private static final VoxelShape[] SHAPES = new VoxelShape[6];

	static {
		for (Direction face : Direction.values()) {
			Direction top = face.getOpposite();
			Direction d = null;
			for (Direction candidate : Direction.values()) {
				if (candidate.getAxis() != face.getAxis()) {
					d = candidate;
					break;
				}
			}
			for (int r = 0; r < 4; r++) {
				SIDES[face.ordinal()][r] = d;
				d = Direction.getNearest(d.getUnitVec3i().cross(top.getUnitVec3i()), d);
			}
			SHAPES[face.ordinal()] = Shapes.create(plate(face));
		}
	}

	private final GateKind kind;
	private int rotation;
	private int shape;
	private final GateLogic.State state = new GateLogic.State();
	/** Inputs as last read (0–15 per relative side). */
	private final int[] inputs = new int[4];
	/** Game time of the pending reaction to an input change, or -1. */
	private long inputDue = -1;
	private boolean started;

	public GatePart(PartType type, GateKind kind) {
		super(type);
		this.kind = kind;
		this.shape = kind.defaultShape();
	}

	public GateKind kind() {
		return kind;
	}

	public int rotation() {
		return rotation;
	}

	public int shapeIndex() {
		return shape;
	}

	public int output(int side) {
		return state.out[side];
	}

	public int input(int side) {
		return inputs[side];
	}

	/** World direction of relative side {@code side} of a gate in {@code slot} turned by {@code rotation}. */
	public static Direction side(int slot, int rotation, int side) {
		return SIDES[slot][(rotation + side) & 3];
	}

	/** Relative side facing the world direction {@code direction}, or -1 (the support or top). */
	public static int relative(int slot, int rotation, Direction direction) {
		for (int side = 0; side < 4; side++) {
			if (side(slot, rotation, side) == direction) {
				return side;
			}
		}
		return -1;
	}

	/** The plate in block coordinates. */
	public static AABB plate(Direction face) {
		double h = HEIGHT;
		return switch (face) {
			case DOWN -> new AABB(0, 0, 0, 1, h, 1);
			case UP -> new AABB(0, 1 - h, 0, 1, 1, 1);
			case NORTH -> new AABB(0, 0, 0, 1, 1, h);
			case SOUTH -> new AABB(0, 0, 1 - h, 1, 1, 1);
			case WEST -> new AABB(0, 0, 0, h, 1, 1);
			case EAST -> new AABB(1 - h, 0, 0, 1, 1, 1);
		};
	}

	/** Front points where the player looks (along the face), like a vanilla repeater. */
	@Override
	public void onPlacedBy(int slot, @Nullable Player player) {
		if (player == null || slot >= 6) {
			return;
		}
		Vec3 look = player.getLookAngle();
		double best = -Double.MAX_VALUE;
		for (int r = 0; r < 4; r++) {
			Direction front = SIDES[slot][r];
			double dot = look.x * front.getStepX() + look.y * front.getStepY() + look.z * front.getStepZ();
			if (dot > best) {
				best = dot;
				rotation = r;
			}
		}
	}

	@Override
	public VoxelShape shape(int slot) {
		return SHAPES[slot];
	}

	@Override
	public VoxelShape collisionShape(int slot) {
		return SHAPES[slot];
	}

	@Override
	public boolean attachesWire(int slot, Direction side, boolean bundled) {
		int rel = relative(slot, rotation, side);
		return !bundled && rel >= 0 && ((kind.inputs(shape) | kind.outputs(shape)) & 1 << rel) != 0;
	}

	@Override
	public int weakSignal(PartHostBlockEntity host, int slot, Direction side) {
		int rel = relative(slot, rotation, side);
		return rel >= 0 && (kind.outputs(shape) & 1 << rel) != 0 ? state.out[rel] : 0;
	}

	@Override
	public int strongSignal(PartHostBlockEntity host, int slot, Direction side) {
		return weakSignal(host, slot, side);
	}

	private boolean readInputs(PartHostBlockEntity host, int slot) {
		BlockPos pos = host.getBlockPos();
		int enabled = kind.inputs(shape);
		boolean changed = false;
		for (int rel = 0; rel < 4; rel++) {
			int value = 0;
			if ((enabled & 1 << rel) != 0) {
				Direction direction = side(slot, rotation, rel);
				value = host.getLevel().getSignal(pos.relative(direction), direction);
			}
			changed |= inputs[rel] != value;
			inputs[rel] = value;
		}
		return changed;
	}

	@Override
	public void onNeighborChanged(PartHostBlockEntity host, int slot) {
		if (!(host.getLevel() instanceof ServerLevel level)) {
			return;
		}
		boolean changed = readInputs(host, slot);
		if ((changed || !started) && inputDue < 0) {
			inputDue = level.getGameTime() + GateLogic.inputDelay(kind, shape);
			host.requestTick();
		}
		if (changed) {
			host.partsUpdated();
		}
	}

	@Override
	public long nextTick() {
		if (inputDue < 0) {
			return state.wake;
		}
		return state.wake < 0 ? inputDue : Math.min(inputDue, state.wake);
	}

	@Override
	public void onScheduledTick(PartHostBlockEntity host, int slot) {
		if (!(host.getLevel() instanceof ServerLevel level)) {
			return;
		}
		long now = level.getGameTime();
		boolean inputTime = inputDue >= 0 && now >= inputDue;
		boolean timerTime = state.wake >= 0 && now >= state.wake;
		if (!inputTime && !timerTime) {
			return;
		}
		if (inputTime) {
			inputDue = -1;
		}
		started = true;
		readInputs(host, slot);
		evaluate(host, slot, level, now);
	}

	private void evaluate(PartHostBlockEntity host, int slot, ServerLevel level, long now) {
		int[] before = Arrays.copyOf(state.out, 4);
		BlockPos pos = host.getBlockPos();
		GateLogic.update(kind, shape, state, inputs, now, new GateLogic.Env() {
			@Override
			public int light(int mode) {
				BlockPos above = pos.relative(Direction.values()[slot].getOpposite());
				return switch (mode) {
					case 0 -> Math.max(0, level.getBrightness(LightLayer.SKY, above) - level.getSkyDarken());
					case 1 -> level.getBrightness(LightLayer.BLOCK, above);
					default -> level.getMaxLocalRawBrightness(above);
				};
			}

			@Override
			public boolean raining() {
				return level.isRainingAt(pos.relative(Direction.values()[slot].getOpposite()))
					|| level.isRaining() && level.canSeeSky(pos);
			}

			@Override
			public int random() {
				return level.getRandom().nextInt();
			}
		});
		outputsChanged(host, slot, before);
	}

	/** Saves, redraws and tells the blocks on changed output sides. */
	private void outputsChanged(PartHostBlockEntity host, int slot, int[] before) {
		host.partsUpdated();
		Block block = host.getBlockState().getBlock();
		for (int rel = 0; rel < 4; rel++) {
			if (before[rel] != state.out[rel]) {
				BlockPos target = host.getBlockPos().relative(side(slot, rotation, rel));
				host.getLevel().neighborChanged(target, block, null);
				host.getLevel().updateNeighborsAt(target, block);
			}
		}
	}

	/** Wrench: rotate. Empty hand: next configuration (the toggle latch flips instead). */
	@Override
	public boolean onUse(PartHostBlockEntity host, int slot, Player player, ItemStack stack) {
		boolean screwdriver = WrenchItem.isWrench(stack);
		if (!screwdriver && !stack.isEmpty()) {
			return false;
		}
		if (!(host.getLevel() instanceof ServerLevel level)) {
			return true;
		}
		int[] before = Arrays.copyOf(state.out, 4);
		if (screwdriver) {
			// clear the old output sides before turning
			Arrays.fill(state.out, 0);
			outputsChanged(host, slot, before);
			before = Arrays.copyOf(state.out, 4);
			rotation = player.isShiftKeyDown() ? (rotation + 3) & 3 : (rotation + 1) & 3;
		} else if (kind == GateKind.TOGGLE_LATCH) {
			GateLogic.toggle(state);
		} else if (kind.shapes() > 1) {
			Arrays.fill(state.out, 0);
			outputsChanged(host, slot, before);
			before = Arrays.copyOf(state.out, 4);
			shape = (shape + 1) % kind.shapes();
			state.wake = -1;
			state.phase = 0;
			player.sendOverlayMessage(GateConfig.describe(kind, shape));
		} else {
			return false;
		}
		readInputs(host, slot);
		evaluate(host, slot, level, level.getGameTime());
		host.partsReshaped();
		host.requestTick();
		return true;
	}

	@Override
	public void save(ValueOutput output) {
		output.putInt("rotation", rotation);
		output.putInt("shape", shape);
		output.putIntArray("out", state.out);
		output.putIntArray("in", inputs);
		output.putInt("lastIn", state.lastIn);
		output.putInt("mem", state.mem);
		output.putInt("phase", state.phase);
		output.putLong("wake", state.wake);
		output.putLong("inputDue", inputDue);
		output.putBoolean("started", started);
	}

	@Override
	public void load(ValueInput input) {
		rotation = input.getIntOr("rotation", 0) & 3;
		shape = Math.floorMod(input.getIntOr("shape", kind.defaultShape()), kind.shapes());
		copy(input.getIntArray("out").orElse(new int[0]), state.out);
		copy(input.getIntArray("in").orElse(new int[0]), inputs);
		state.lastIn = input.getIntOr("lastIn", 0);
		state.mem = input.getIntOr("mem", 0);
		state.phase = input.getIntOr("phase", 0);
		state.wake = input.getLongOr("wake", -1L);
		inputDue = input.getLongOr("inputDue", -1L);
		started = input.getBooleanOr("started", false);
	}

	private static void copy(int[] from, int[] to) {
		Arrays.fill(to, 0);
		System.arraycopy(from, 0, to, 0, Math.min(from.length, to.length));
	}

	@Override
	public Object renderState(int slot) {
		int on = 0;
		for (int rel = 0; rel < 4; rel++) {
			if (state.out[rel] > 0 || inputs[rel] > 0) {
				on |= 1 << rel;
			}
		}
		return new GateRender(slot, rotation, kind, kind.inputs(shape), kind.outputs(shape), on);
	}
}

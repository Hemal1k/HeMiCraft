package dev.hemicraft.redstone.part;

import dev.hemicraft.redstone.RedstoneContent;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.blockgetter.v2.RenderDataBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import net.minecraft.core.HolderGetter;

/**
 * Holds up to six face parts and one centre part (ADR-0005). It caches the combined shape, syncs its parts to clients
 * and hands an immutable snapshot of them to the client model ({@link RenderDataBlockEntity}).
 */
public class PartHostBlockEntity extends BlockEntity implements RenderDataBlockEntity {
	public static final int SLOTS = 7;
	public static final int CENTRE = 6;

	private final Part[] parts = new Part[SLOTS];
	private VoxelShape shape = Shapes.empty();
	private VoxelShape collision = Shapes.empty();
	private List<Object> renderData = List.of();
	/** Game time of the scheduled tick this host asked for, or -1 (not saved: after loading the host reschedules). */
	private long scheduledAt = -1;

	public PartHostBlockEntity(BlockPos pos, BlockState state) {
		super(RedstoneContent.PART_HOST_ENTITY, pos, state);
	}

	public @Nullable Part part(int slot) {
		return parts[slot];
	}

	public boolean isEmpty() {
		for (Part part : parts) {
			if (part != null) {
				return false;
			}
		}
		return true;
	}

	public VoxelShape shape() {
		return shape;
	}

	public VoxelShape collisionShape() {
		return collision;
	}

	/**
	 * Puts {@code part} into {@code slot} at {@code pos}, creating a part host in a free space first. Returns false if
	 * the space is taken by something else or the slot is occupied.
	 */
	public static boolean place(Level level, BlockPos pos, int slot, Part part) {
		BlockState state = level.getBlockState(pos);
		if (!(level.getBlockEntity(pos) instanceof PartHostBlockEntity)) {
			if (!state.canBeReplaced()) {
				return false;
			}
			level.setBlock(pos, RedstoneContent.PART_HOST.defaultBlockState(), Block.UPDATE_ALL);
		}
		if (!(level.getBlockEntity(pos) instanceof PartHostBlockEntity host) || host.parts[slot] != null) {
			return false;
		}
		host.parts[slot] = part;
		host.changed(true);
		return true;
	}

	/** Removes the part in {@code slot}, dropping its item if {@code drop}; removes the host when it becomes empty. */
	public void removePart(int slot, boolean drop) {
		Part part = parts[slot];
		if (part == null || level == null) {
			return;
		}
		parts[slot] = null;
		if (drop) {
			Vec3 center = Vec3.atCenterOf(worldPosition);
			Containers.dropItemStack(level, center.x, center.y, center.z, part.drop());
		}
		Block block = getBlockState().getBlock();
		if (isEmpty()) {
			level.removeBlock(worldPosition, false);
		} else {
			changed(true);
		}
		if (slot < CENTRE) {
			// the part may have strongly powered the block it lay on
			level.updateNeighborsAt(worldPosition.relative(Direction.values()[slot]), block);
		}
	}

	/**
	 * The outline for a player: only the part they look at when the block holds several, so the highlight shows which
	 * part a click will hit. Picking uses the same shape, which keeps the two consistent.
	 */
	public VoxelShape shapeFor(Player player) {
		int count = 0;
		for (int slot = 0; slot < SLOTS; slot++) {
			if (parts[slot] != null) {
				count++;
			}
		}
		if (count < 2) {
			return shape;
		}
		int slot = pick(player);
		return slot >= 0 ? parts[slot].shape(slot) : shape;
	}

	/** The slot of the part the player looks at, or -1. */
	public int pick(Player player) {
		Vec3 from = player.getEyePosition();
		Vec3 to = from.add(player.getViewVector(1.0F).scale(player.blockInteractionRange() + 1.0));
		int best = -1;
		double bestDistance = Double.MAX_VALUE;
		for (int slot = 0; slot < SLOTS; slot++) {
			if (parts[slot] == null) {
				continue;
			}
			BlockHitResult hit = parts[slot].shape(slot).clip(from, to, worldPosition);
			if (hit != null) {
				double distance = hit.getLocation().distanceToSqr(from);
				if (distance < bestDistance) {
					bestDistance = distance;
					best = slot;
				}
			}
		}
		return best;
	}

	/** Signal or look changed (no part added or removed): save, sync and redraw. */
	public void partsUpdated() {
		changed(false);
	}

	/** A part changed its sides (rotated, reconfigured): like adding a part, neighbours and wires re-check. */
	public void partsReshaped() {
		changed(true);
	}

	/**
	 * Makes sure a scheduled tick is pending for the earliest {@link Part#nextTick()}. Vanilla keeps one scheduled tick
	 * per position, so an earlier request replaces the pending one.
	 */
	public void requestTick() {
		if (!(level instanceof ServerLevel server)) {
			return;
		}
		long next = Long.MAX_VALUE;
		for (Part part : parts) {
			if (part != null && part.nextTick() >= 0) {
				next = Math.min(next, part.nextTick());
			}
		}
		if (next == Long.MAX_VALUE) {
			return;
		}
		long now = server.getGameTime();
		long at = Math.max(now + 1, next);
		if (scheduledAt > now && scheduledAt <= at) {
			return;
		}
		server.getBlockTicks().clearArea(new net.minecraft.world.level.levelgen.structure.BoundingBox(worldPosition));
		server.scheduleTick(worldPosition, getBlockState().getBlock(), (int) Math.min(Integer.MAX_VALUE, at - now));
		scheduledAt = at;
	}

	private void changed(boolean structural) {
		rebuild();
		setChanged();
		if (level instanceof ServerLevel server) {
			BlockState state = getBlockState();
			int light = 0;
			for (Part part : parts) {
				if (part != null) {
					light = Math.max(light, part.lightLevel());
				}
			}
			if (state.hasProperty(PartHostBlock.LIGHT) && state.getValue(PartHostBlock.LIGHT) != light) {
				server.setBlock(worldPosition, state.setValue(PartHostBlock.LIGHT, light), Block.UPDATE_ALL);
			}
			server.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
			if (structural) {
				server.updateNeighborsAt(worldPosition, state.getBlock());
				notifyDiagonals(server);
				neighborChanged();
			}
		}
	}

	/** Wires link around block edges, so hosts diagonal to this one must re-check too. */
	private void notifyDiagonals(ServerLevel server) {
		for (Direction a : Direction.values()) {
			for (Direction b : Direction.values()) {
				if (a.getAxis() != b.getAxis() && a.ordinal() < b.ordinal()
						&& server.isLoaded(worldPosition.relative(a).relative(b))
						&& server.getBlockEntity(worldPosition.relative(a).relative(b)) instanceof PartHostBlockEntity other) {
					other.neighborChanged();
				}
			}
		}
	}

	/** A neighbour changed: drop parts that lost their support, then let the parts react. */
	public void neighborChanged() {
		if (!(level instanceof ServerLevel server)) {
			return;
		}
		for (int slot = 0; slot < CENTRE; slot++) {
			if (parts[slot] != null && !hasSupport(server, worldPosition, slot)) {
				removePart(slot, true);
				if (level.getBlockEntity(worldPosition) != this) {
					return;
				}
			}
		}
		for (int slot = 0; slot < SLOTS; slot++) {
			if (parts[slot] != null) {
				parts[slot].onNeighborChanged(this, slot);
			}
		}
		if (scheduledAt < 0 && level.getBlockEntity(worldPosition) == this) {
			requestTick(); // a frame moved the host here and left its scheduled tick behind
		}
	}

	public void scheduledTick() {
		scheduledAt = -1;
		for (int slot = 0; slot < SLOTS; slot++) {
			if (parts[slot] != null) {
				parts[slot].onScheduledTick(this, slot);
			}
		}
		if (level != null && level.getBlockEntity(worldPosition) == this) {
			requestTick();
		}
	}

	/** Face parts need a sturdy face of the block they lie on. */
	public static boolean hasSupport(Level level, BlockPos pos, int slot) {
		if (slot == CENTRE) {
			return true;
		}
		Direction face = Direction.values()[slot];
		BlockPos support = pos.relative(face);
		BlockState state = level.getBlockState(support);
		if (level.getBlockEntity(support) instanceof PistonMovingBlockEntity moving) {
			state = moving.getMovedState(); // a frame is carrying the support along
		}
		return state.isFaceSturdy(level, support, face.getOpposite());
	}

	public int weakSignal(Direction side) {
		int signal = 0;
		for (int slot = 0; slot < SLOTS; slot++) {
			if (parts[slot] != null) {
				signal = Math.max(signal, parts[slot].weakSignal(this, slot, side));
			}
		}
		return signal;
	}

	public int strongSignal(Direction side) {
		int signal = 0;
		for (int slot = 0; slot < SLOTS; slot++) {
			if (parts[slot] != null) {
				signal = Math.max(signal, parts[slot].strongSignal(this, slot, side));
			}
		}
		return signal;
	}

	public ItemStack firstItem() {
		for (Part part : parts) {
			if (part != null) {
				return part.drop();
			}
		}
		return ItemStack.EMPTY;
	}

	private void rebuild() {
		VoxelShape newShape = Shapes.empty();
		VoxelShape newCollision = Shapes.empty();
		List<Object> render = new ArrayList<>();
		for (int slot = 0; slot < SLOTS; slot++) {
			Part part = parts[slot];
			if (part != null) {
				newShape = Shapes.or(newShape, part.shape(slot));
				newCollision = Shapes.or(newCollision, part.collisionShape(slot));
				Object state = part.renderState(slot);
				if (state != null) {
					render.add(state);
				}
			}
		}
		shape = newShape.optimize();
		collision = newCollision.optimize();
		renderData = List.copyOf(render);
	}

	@Override
	public Object getRenderData() {
		return renderData;
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		if (level != null) {
			Vec3 center = Vec3.atCenterOf(pos);
			for (int slot = 0; slot < SLOTS; slot++) {
				if (parts[slot] != null) {
					Containers.dropItemStack(level, center.x, center.y, center.z, parts[slot].drop());
					parts[slot] = null;
				}
			}
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		for (int slot = 0; slot < SLOTS; slot++) {
			parts[slot] = null;
			ValueInput child = input.child("part" + slot).orElse(null);
			if (child == null) {
				continue;
			}
			PartType type = PartType.byId(child.getStringOr("id", ""));
			if (type != null) {
				Part part = type.create();
				part.load(child);
				parts[slot] = part;
			}
		}
		rebuild();
		if (level != null && level.isClientSide()) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE);
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		for (int slot = 0; slot < SLOTS; slot++) {
			if (parts[slot] != null) {
				ValueOutput child = output.child("part" + slot);
				child.putString("id", parts[slot].type().id());
				parts[slot].save(child);
			}
		}
	}

	@Override
	public ClientboundBlockEntityDataPacket getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
		return saveCustomOnly(registries);
	}
}

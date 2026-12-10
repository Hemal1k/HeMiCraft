package dev.hemicraft.logistics.pipe;

import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * What is fitted onto a pipe from outside (ADR-0034): a facade per side, a full-face plate showing another block, and
 * the paint colour of an item pipe. Kept by the pipe's block entity, saved with it and sent to clients.
 */
public final class PipeCovers {
	/** Thickness of a facade plate in blocks. */
	public static final double THICKNESS = 1.0 / 16.0;
	private static final VoxelShape[] PLATES = new VoxelShape[6];

	static {
		double t = THICKNESS * 16;
		PLATES[Direction.DOWN.ordinal()] = Block.box(0, 0, 0, 16, t, 16);
		PLATES[Direction.UP.ordinal()] = Block.box(0, 16 - t, 0, 16, 16, 16);
		PLATES[Direction.NORTH.ordinal()] = Block.box(0, 0, 0, 16, 16, t);
		PLATES[Direction.SOUTH.ordinal()] = Block.box(0, 0, 16 - t, 16, 16, 16);
		PLATES[Direction.WEST.ordinal()] = Block.box(0, 0, 0, t, 16, 16);
		PLATES[Direction.EAST.ordinal()] = Block.box(16 - t, 0, 0, 16, 16, 16);
	}

	private final BlockEntity owner;
	private final @Nullable BlockState[] facades = new BlockState[6];
	private @Nullable DyeColor color;

	public PipeCovers(BlockEntity owner) {
		this.owner = owner;
	}

	public @Nullable BlockState facade(Direction side) {
		return facades[side.ordinal()];
	}

	public boolean hasFacades() {
		for (BlockState facade : facades) {
			if (facade != null) {
				return true;
			}
		}
		return false;
	}

	public void setFacade(Direction side, @Nullable BlockState facade) {
		facades[side.ordinal()] = facade;
		changed();
	}

	public @Nullable DyeColor color() {
		return color;
	}

	public void setColor(@Nullable DyeColor color) {
		this.color = color;
		changed();
	}

	/** The pipe's own shape with the facade plates added. */
	public VoxelShape withPlates(VoxelShape shape) {
		for (Direction side : Direction.values()) {
			if (facades[side.ordinal()] != null) {
				shape = Shapes.or(shape, PLATES[side.ordinal()]);
			}
		}
		return shape;
	}

	/** The facade items to give back when the pipe is removed. */
	public void dropAll(Level level, BlockPos pos) {
		for (Direction side : Direction.values()) {
			BlockState facade = facades[side.ordinal()];
			if (facade != null) {
				Block.popResource(level, pos, FacadeItem.of(facade.getBlock(), 1));
				facades[side.ordinal()] = null;
			}
		}
	}

	private void changed() {
		owner.setChanged();
		Level level = owner.getLevel();
		if (level != null && !level.isClientSide()) {
			level.sendBlockUpdated(owner.getBlockPos(), owner.getBlockState(), owner.getBlockState(), Block.UPDATE_ALL);
		}
	}

	public void load(ValueInput input) {
		for (Direction side : Direction.values()) {
			facades[side.ordinal()] = input.read("facade_" + side.getSerializedName(), BlockState.CODEC)
				.filter(state -> FacadeItem.valid(state.getBlock())).orElse(null);
		}
		color = input.getString("color").map(name -> DyeColor.byName(name, null)).orElse(null);
	}

	public void save(ValueOutput output) {
		for (Direction side : Direction.values()) {
			BlockState facade = facades[side.ordinal()];
			if (facade != null) {
				output.store("facade_" + side.getSerializedName(), BlockState.CODEC, facade);
			}
		}
		if (color != null) {
			output.putString("color", color.getSerializedName().toLowerCase(Locale.ROOT));
		}
	}

	/** Block entity of a pipe that can carry covers. */
	public interface Holder {
		PipeCovers covers();
	}

	/** Copy of a facade item for {@code side}, or empty. */
	public ItemStack facadeItem(Direction side) {
		BlockState facade = facades[side.ordinal()];
		return facade == null ? ItemStack.EMPTY : FacadeItem.of(facade.getBlock(), 1);
	}
}

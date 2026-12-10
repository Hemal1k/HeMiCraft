package dev.hemicraft.redstone.lamp;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Project Red style light fixture or cage lamp (ADR-0033): a small coloured lamp mounted on the face it was placed
 * against, lit by redstone like {@link LampBlock}. {@link #FACING} points away from the supporting block; without
 * support it drops.
 */
public class LightFixtureBlock extends LampBlock {
	public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;

	/** The two shapes; boxes are in pixels for a lamp standing on the floor, {@code {lo, hi, half width}}. */
	public enum Kind {
		FIXTURE("fixture", new int[][] {{0, 2, 4}, {2, 7, 3}}),
		CAGE("cage", new int[][] {{0, 1, 4}, {1, 10, 3}, {10, 11, 4}});

		private final String id;
		private final int[][] boxes;

		Kind(String id, int[][] boxes) {
			this.id = id;
			this.boxes = boxes;
		}

		public String id() {
			return id;
		}
	}

	private final Kind kind;
	private final Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);

	public LightFixtureBlock(DyeColor color, boolean inverted, Kind kind, Properties properties) {
		super(color, inverted, properties);
		this.kind = kind;
		registerDefaultState(defaultBlockState().setValue(FACING, Direction.UP));
		for (Direction facing : Direction.values()) {
			VoxelShape shape = Shapes.empty();
			for (int[] box : kind.boxes) {
				shape = Shapes.or(shape, box(facing, box[0], box[1], box[2]));
			}
			shapes.put(facing, shape.optimize());
		}
	}

	public Kind kind() {
		return kind;
	}

	/** A centred box {@code 2 * half} wide, from {@code lo} to {@code hi} pixels away from the supporting face. */
	static VoxelShape box(Direction facing, int lo, int hi, int half) {
		double a = 8 - half;
		double b = 8 + half;
		return switch (facing) {
			case UP -> Block.box(a, lo, a, b, hi, b);
			case DOWN -> Block.box(a, 16 - hi, a, b, 16 - lo, b);
			case NORTH -> Block.box(a, a, 16 - hi, b, b, 16 - lo);
			case SOUTH -> Block.box(a, a, lo, b, b, hi);
			case WEST -> Block.box(16 - hi, a, a, 16 - lo, b, b);
			case EAST -> Block.box(lo, a, a, hi, b, b);
		};
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(FACING);
	}

	@Override
	public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockState state = super.getStateForPlacement(context).setValue(FACING, context.getClickedFace());
		return state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return shapes.get(state.getValue(FACING));
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		Direction facing = state.getValue(FACING);
		return Block.canSupportCenter(level, pos.relative(facing.getOpposite()), facing);
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
			BlockPos neighborPos, BlockState neighborState, RandomSource random) {
		return direction == state.getValue(FACING).getOpposite() && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState()
			: super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
	}
}

package dev.hemicraft.materials;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * Rubber log (IC2 mechanic). Naturally generated logs may carry a resin spot on one horizontal side.
 * A wet spot gives resin to a treetap and turns dry; dry spots slowly become wet again (random tick).
 * Player-placed logs never have a spot.
 */
public class RubberLogBlock extends RotatedPillarBlock {
	public static final EnumProperty<Resin> RESIN = EnumProperty.create("resin", Resin.class);
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	/** Average random ticks until a dry spot refills (≈ 1/14 per random tick, like IC2's slow regrowth). */
	static final int REFILL_CHANCE = 14;

	public RubberLogBlock(Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState().setValue(RESIN, Resin.NONE).setValue(FACING, Direction.NORTH));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(RESIN, FACING);
	}

	@Override
	protected boolean isRandomlyTicking(BlockState state) {
		return state.getValue(RESIN) == Resin.DRY;
	}

	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (state.getValue(RESIN) == Resin.DRY && random.nextInt(REFILL_CHANCE) == 0) {
			level.setBlock(pos, state.setValue(RESIN, Resin.WET), Block.UPDATE_CLIENTS);
		}
	}
}

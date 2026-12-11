package dev.hemicraft.logistics.farm;

import dev.hemicraft.logistics.quarry.Drill;
import dev.hemicraft.materials.Materials;
import dev.hemicraft.materials.Resin;
import dev.hemicraft.materials.RubberLogBlock;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** What the farming machine can plant and harvest. */
final class Crops {
	private static final long COST = 80;
	private static final long COST_PER_LOG = 60;
	private static final int MOST_LOGS = 200;
	private static final int MOST_LEAVES = 500;
	/** Horizontal distance a tree may reach from its lowest log. */
	private static final int TREE_REACH = 6;

	private Crops() {
	}

	/** @param action does it and returns what was gained */
	record Harvest(long cost, List<BlockPos> blocks, Function<ServerLevel, List<ItemStack>> action) {
		List<ItemStack> take(ServerLevel level) {
			return action.apply(level);
		}
	}

	static boolean plantable(Block block) {
		return block instanceof CropBlock || block instanceof StemBlock || block instanceof NetherWartBlock || block instanceof SweetBerryBushBlock
			|| block instanceof SaplingBlock;
	}

	static boolean isStem(BlockState state) {
		return state.getBlock() instanceof StemBlock || state.getBlock() instanceof AttachedStemBlock;
	}

	static @Nullable Harvest ripe(ServerLevel level, BlockPos pos, BlockState state) {
		Block block = state.getBlock();
		if (block instanceof CropBlock crop && crop.isMaxAge(state)
				|| block instanceof NetherWartBlock && state.getValue(NetherWartBlock.AGE) == NetherWartBlock.MAX_AGE) {
			return new Harvest(COST, List.of(pos), at -> replant(at, pos, state));
		}
		if (block instanceof SweetBerryBushBlock && state.getValue(SweetBerryBushBlock.AGE) == SweetBerryBushBlock.MAX_AGE) {
			return new Harvest(COST, List.of(pos), at -> {
				List<ItemStack> berries = Block.getDrops(state, at, pos, null, null, ItemStack.EMPTY);
				at.setBlock(pos, state.setValue(SweetBerryBushBlock.AGE, 1), Block.UPDATE_ALL);
				return berries;
			});
		}
		if (block == Blocks.SUGAR_CANE || block == Blocks.CACTUS || block == Blocks.BAMBOO) {
			return stalk(level, pos, block);
		}
		if ((block == Blocks.PUMPKIN || block == Blocks.MELON) && Direction.Plane.HORIZONTAL.stream().anyMatch(side -> {
			BlockState stem = level.getBlockState(pos.relative(side));
			return stem.getBlock() instanceof AttachedStemBlock && stem.getValue(AttachedStemBlock.FACING) == side.getOpposite();
		})) {
			return new Harvest(COST, List.of(pos), at -> Drill.mine(at, pos, state));
		}
		return state.is(BlockTags.LOGS) && !level.getBlockState(pos.below()).is(BlockTags.LOGS) ? tree(level, pos, state) : null;
	}

	/** One of the seeds in the harvest is planted again. */
	private static List<ItemStack> replant(ServerLevel level, BlockPos pos, BlockState state) {
		List<ItemStack> drops = Drill.mine(level, pos, state);
		plantFrom(drops, level, pos, state.getBlock());
		return drops;
	}

	private static void plantFrom(List<ItemStack> drops, ServerLevel level, BlockPos pos, @Nullable Block wanted) {
		for (ItemStack drop : drops) {
			if (drop.getItem() instanceof BlockItem item && (wanted == null ? item.getBlock() instanceof SaplingBlock : item.getBlock() == wanted)
					&& item.getBlock().defaultBlockState().canSurvive(level, pos)) {
				level.setBlock(pos, item.getBlock().defaultBlockState(), Block.UPDATE_ALL);
				drop.shrink(1);
				return;
			}
		}
	}

	/** Sugar cane, cactus and bamboo: everything above the lowest block, from the top down. */
	private static @Nullable Harvest stalk(ServerLevel level, BlockPos pos, Block block) {
		List<BlockPos> blocks = new ArrayList<>();
		for (BlockPos at = pos.above(); level.getBlockState(at).is(block); at = at.above()) {
			blocks.addFirst(at);
		}
		return blocks.isEmpty() ? null : new Harvest(COST, blocks, at -> mine(at, blocks));
	}

	private static List<ItemStack> mine(ServerLevel level, Iterable<BlockPos> blocks) {
		List<ItemStack> drops = new ArrayList<>();
		for (BlockPos pos : blocks) {
			for (ItemStack drop : Drill.mine(level, pos, level.getBlockState(pos))) {
				drops.stream().filter(stack -> ItemStack.isSameItemSameComponents(stack, drop) && stack.getCount() < stack.getMaxStackSize()).findFirst()
					.ifPresentOrElse(stack -> {
						int moved = Math.min(drop.getCount(), stack.getMaxStackSize() - stack.getCount());
						stack.grow(moved);
						drop.shrink(moved);
						if (!drop.isEmpty()) {
							drops.add(drop);
						}
					}, () -> drops.add(drop));
			}
		}
		return drops;
	}

	/**
	 * Logs and natural leaves that belong together; logs without such leaves are a building. A rubber tree is tapped as long
	 * as it has places for resin.
	 */
	private static @Nullable Harvest tree(ServerLevel level, BlockPos base, BlockState baseState) {
		Set<BlockPos> logs = new LinkedHashSet<>();
		Set<BlockPos> leaves = new LinkedHashSet<>();
		Deque<BlockPos> queue = new ArrayDeque<>(List.of(base));
		logs.add(base);
		while (!queue.isEmpty()) {
			BlockPos at = queue.poll();
			boolean fromLog = logs.contains(at);
			for (BlockPos near : BlockPos.betweenClosed(at.offset(-1, fromLog ? 0 : -1, -1), at.offset(1, 1, 1))) {
				BlockState state = level.getBlockState(near);
				if (Math.abs(near.getX() - base.getX()) > TREE_REACH || Math.abs(near.getZ() - base.getZ()) > TREE_REACH) {
					continue;
				}
				if (fromLog && state.is(baseState.getBlock()) && logs.size() < MOST_LOGS && !logs.contains(near)) {
					logs.add(near.immutable());
					queue.add(near.immutable());
				} else if (state.getBlock() instanceof LeavesBlock && !state.getValue(LeavesBlock.PERSISTENT) && leaves.size() < MOST_LEAVES
						&& near.distManhattan(at) == 1 && !leaves.contains(near)
						&& (fromLog || state.getValue(LeavesBlock.DISTANCE) > level.getBlockState(at).getValue(LeavesBlock.DISTANCE))) {
					leaves.add(near.immutable());
					queue.add(near.immutable());
				}
			}
		}
		if (leaves.isEmpty()) {
			return null;
		}
		if (baseState.getBlock() instanceof RubberLogBlock) {
			List<BlockPos> spots = logs.stream().filter(pos -> level.getBlockState(pos).getValue(RubberLogBlock.RESIN) != Resin.NONE).toList();
			if (!spots.isEmpty()) {
				List<BlockPos> wet = spots.stream().filter(pos -> level.getBlockState(pos).getValue(RubberLogBlock.RESIN) == Resin.WET).toList();
				return wet.isEmpty() ? null : new Harvest(COST, wet, at -> tap(at, wet));
			}
		}
		List<BlockPos> blocks = new ArrayList<>(leaves);
		blocks.addAll(logs);
		return new Harvest(logs.size() * COST_PER_LOG, blocks, at -> {
			List<ItemStack> drops = mine(at, blocks);
			plantFrom(drops, at, base, null);
			return drops;
		});
	}

	/** As much as a treetap gets. */
	private static List<ItemStack> tap(ServerLevel level, List<BlockPos> spots) {
		int amount = 0;
		for (BlockPos pos : spots) {
			amount += 1 + level.getRandom().nextInt(3);
			level.setBlock(pos, level.getBlockState(pos).setValue(RubberLogBlock.RESIN, Resin.DRY), Block.UPDATE_ALL);
		}
		return new ArrayList<>(List.of(new ItemStack(Materials.RESIN, amount)));
	}
}

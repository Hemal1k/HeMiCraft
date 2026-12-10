package dev.hemicraft.logistics.farm;

import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.core.Protection;
import dev.hemicraft.logistics.LogisticsContent;
import dev.hemicraft.logistics.quarry.Drill;
import dev.hemicraft.machine.MachineBlockEntity;
import dev.hemicraft.machine.MachineLayout;
import dev.hemicraft.machine.MachineMenu;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Tends the 9 x 9 blocks around it at its own height (ADR-0059): harvests what is ripe, plants again, taps rubber trees and
 * fells the others. Standing on the water in the middle of a field it reaches all of it. Pays only for work it does.
 */
public class FarmingMachineBlockEntity extends MachineBlockEntity {
	public static final int SEEDS = 6;
	public static final int BUFFER = 9;
	public static final int RADIUS = 4;
	private static final int WIDTH = 2 * RADIUS + 1;
	public static final long MAX_DRAW = 32;
	public static final long PLANT_COST = 40;
	/** Ticks for looking at one place. */
	private static final int STEP = 4;
	/** Saplings stand this far apart. */
	private static final int TREE_SPACING = 4;
	/** Of every kind of seed this many are kept for planting. */
	private static final int SEED_STOCK = 16;

	private int cursor;
	private long saved;
	private int rest;
	/** Found something to do since it began at the first place. */
	private boolean busy;

	public FarmingMachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state, 4_000, EnergyTier.LV, EnergyTier.LV.packet(), EnergyTier.ULV, 0);
	}

	@Override
	public MachineLayout layout() {
		return LogisticsContent.FARMING_MACHINE_LAYOUT;
	}

	@Override
	protected MenuType<MachineMenu> menuType() {
		return LogisticsContent.FARMING_MACHINE_MENU;
	}

	@Override
	protected boolean acceptsInput(int slot, ItemStack stack) {
		return stack.getItem() instanceof BlockItem item && Crops.plantable(item.getBlock());
	}

	private List<ItemStack> buffer() {
		return items.subList(SEEDS, SEEDS + BUFFER);
	}

	@Override
	protected void tick(ServerLevel level) {
		if (level.getGameTime() % 10 == 0) {
			Drill.flush(level, worldPosition, buffer());
		}
		if (--rest > 0) {
			return;
		}
		rate = 0;
		if (Drill.full(buffer()) || energy.stored() == 0) {
			setActive(level, false);
			return;
		}
		Work work = work(level, worldPosition.offset(cursor % WIDTH - RADIUS, 0, cursor / WIDTH - RADIUS));
		if (work != null && saved < cost(work)) {
			long draw = Math.min(upgrades().draw(MAX_DRAW), Math.min(cost(work) - saved, energy.stored()));
			if (energy.consume(draw)) {
				saved += draw;
				rate = (int) (draw * 10);
			}
			setActive(level, true);
			return;
		}
		if (work != null) {
			saved -= cost(work);
			busy = true;
			give(level, work.action().run());
		}
		cursor = (cursor + 1) % (WIDTH * WIDTH);
		if (cursor == 0) {
			setActive(level, busy);
			busy = false;
		}
		rest = upgrades().time(STEP);
		setChanged();
	}

	/** What to do at one place. */
	private record Work(long cost, Action action) {
	}

	@FunctionalInterface
	private interface Action {
		/** Returns what was gained. */
		List<ItemStack> run();
	}

	private Work work(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (pos.equals(worldPosition)) {
			return null;
		}
		if (state.isAir()) {
			int slot = seedFor(level, pos);
			return slot < 0 || !Protection.mayChange(level, this, pos) ? null : new Work(PLANT_COST, () -> {
				ItemStack seed = items.get(slot);
				level.setBlock(pos, ((BlockItem) seed.getItem()).getBlock().defaultBlockState(), Block.UPDATE_ALL);
				seed.shrink(1);
				return List.of();
			});
		}
		Crops.Harvest harvest = Crops.ripe(level, pos, state);
		if (harvest == null || !harvest.blocks().stream().allMatch(block -> Protection.mayChange(level, this, block))) {
			return null;
		}
		return new Work(harvest.cost(), () -> harvest.take(level));
	}

	/** Saplings have their own places on soil; beside pumpkins and melons stays room for the fruit. */
	private int seedFor(ServerLevel level, BlockPos pos) {
		int x = pos.getX() - worldPosition.getX();
		int z = pos.getZ() - worldPosition.getZ();
		boolean treePlace = x % TREE_SPACING == 0 && z % TREE_SPACING == 0 && !level.getBlockState(pos.below()).is(Blocks.FARMLAND);
		boolean besideStem = Direction.Plane.HORIZONTAL.stream().anyMatch(side -> Crops.isStem(level.getBlockState(pos.relative(side))));
		if (besideStem) {
			return -1;
		}
		for (int slot = 0; slot < SEEDS; slot++) {
			if (items.get(slot).getItem() instanceof BlockItem item) {
				Block block = item.getBlock();
				if (block instanceof SaplingBlock != treePlace || block instanceof StemBlock && (x + z) % 2 != 0) {
					continue;
				}
				if (block.defaultBlockState().canSurvive(level, pos)) {
					return slot;
				}
			}
		}
		return -1;
	}

	private void give(ServerLevel level, List<ItemStack> gained) {
		for (ItemStack stack : gained) {
			for (int slot = 0; slot < SEEDS; slot++) {
				ItemStack seeds = items.get(slot);
				if (ItemStack.isSameItemSameComponents(seeds, stack)) {
					int moved = Math.clamp(SEED_STOCK - seeds.getCount(), 0, stack.getCount());
					seeds.grow(moved);
					stack.shrink(moved);
				}
			}
		}
		Drill.output(level, worldPosition, buffer(), gained.stream().filter(stack -> !stack.isEmpty()).toList());
	}

	private long cost(Work work) {
		return upgrades().cost(work.cost());
	}
}

package dev.hemicraft.logistics.quarry;

import dev.hemicraft.machine.MachineBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Block breaking and item output shared by the quarry and the mining well. */
public final class Drill {
	/** Mined blocks drop what a diamond pickaxe would get (stone gives cobblestone, ores their items). */
	private static final ItemStack TOOL = new ItemStack(Items.DIAMOND_PICKAXE);
	public static final long BASE_COST = 40;
	public static final long COST_PER_HARDNESS = 80;

	private Drill() {
	}

	/** Whether there is something the drill should break here (not air, not a fluid, not unbreakable). */
	public static boolean breakable(ServerLevel level, BlockPos pos, BlockState state) {
		return !state.isAir() && !(state.getBlock() instanceof LiquidBlock) && state.getDestroySpeed(level, pos) >= 0;
	}

	public static boolean unbreakable(ServerLevel level, BlockPos pos, BlockState state) {
		return state.getDestroySpeed(level, pos) < 0;
	}

	/** EU needed to break {@code state}: {@link #BASE_COST} plus {@link #COST_PER_HARDNESS} per point of hardness. */
	public static long cost(ServerLevel level, BlockPos pos, BlockState state) {
		return BASE_COST + (long) Math.ceil(COST_PER_HARDNESS * state.getDestroySpeed(level, pos));
	}

	/** Breaks the block without dropping anything into the world and returns its drops (container contents too). */
	public static List<ItemStack> mine(ServerLevel level, BlockPos pos, BlockState state) {
		BlockEntity blockEntity = level.getBlockEntity(pos);
		List<ItemStack> drops = new ArrayList<>(Block.getDrops(state, level, pos, blockEntity, null, TOOL));
		if (blockEntity instanceof Container container) {
			for (int slot = 0; slot < container.getContainerSize(); slot++) {
				ItemStack stack = container.removeItemNoUpdate(slot);
				if (!stack.isEmpty()) {
					drops.add(stack);
				}
			}
		}
		level.levelEvent(2001, pos, Block.getId(state));
		level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		return drops;
	}

	/**
	 * Puts {@code drops} into the inventories next to {@code machine}, then into its {@code buffer}; whatever is left
	 * falls out on top of the machine.
	 */
	public static void output(ServerLevel level, BlockPos machine, List<ItemStack> buffer, List<ItemStack> drops) {
		for (ItemStack drop : drops) {
			ItemStack rest = pushToNeighbors(level, machine, drop);
			rest = addToBuffer(buffer, rest);
			if (!rest.isEmpty()) {
				Containers.dropItemStack(level, machine.getX() + 0.5, machine.getY() + 1.1, machine.getZ() + 0.5, rest);
			}
		}
	}

	/** Moves buffered items into neighbouring inventories (pipes, chests). */
	public static void flush(ServerLevel level, BlockPos machine, List<ItemStack> buffer) {
		for (int slot = 0; slot < buffer.size(); slot++) {
			if (!buffer.get(slot).isEmpty()) {
				buffer.set(slot, pushToNeighbors(level, machine, buffer.get(slot)));
			}
		}
	}

	public static boolean full(List<ItemStack> buffer) {
		for (ItemStack stack : buffer) {
			if (stack.isEmpty()) {
				return false;
			}
		}
		return true;
	}

	private static ItemStack pushToNeighbors(ServerLevel level, BlockPos machine, ItemStack stack) {
		for (Direction direction : Direction.values()) {
			if (stack.isEmpty()) {
				break;
			}
			if (level.getBlockEntity(machine) instanceof MachineBlockEntity entity && !entity.gives(direction)) {
				continue;
			}
			Storage<ItemVariant> target = ItemStorage.SIDED.find(level, machine.relative(direction), direction.getOpposite());
			if (target == null) {
				continue;
			}
			try (Transaction transaction = Transaction.openOuter()) {
				long moved = target.insert(ItemVariant.of(stack), stack.getCount(), transaction);
				transaction.commit();
				stack = stack.copyWithCount(stack.getCount() - (int) moved);
			}
		}
		return stack;
	}

	private static ItemStack addToBuffer(List<ItemStack> buffer, ItemStack stack) {
		for (int slot = 0; slot < buffer.size() && !stack.isEmpty(); slot++) {
			ItemStack held = buffer.get(slot);
			if (held.isEmpty()) {
				buffer.set(slot, stack);
				return ItemStack.EMPTY;
			}
			if (ItemStack.isSameItemSameComponents(held, stack)) {
				int moved = Math.min(stack.getCount(), held.getMaxStackSize() - held.getCount());
				held.grow(moved);
				stack = stack.copyWithCount(stack.getCount() - moved);
			}
		}
		return stack;
	}
}

package dev.hemicraft.redstone.bench;

import dev.hemicraft.redstone.RedstoneContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Project bench (ADR-0034): a crafting grid that keeps its pattern and an {@link #STORAGE}-slot store that crafting
 * takes ingredients from first. Slots 0–8 are the grid, 9–26 the store; pipes and hoppers reach every slot, so the
 * store can be kept topped up.
 */
public class ProjectBenchBlockEntity extends BaseContainerBlockEntity {
	public static final int GRID = 9;
	public static final int STORAGE = 18;
	public static final int SIZE = GRID + STORAGE;

	private NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);

	public ProjectBenchBlockEntity(BlockPos pos, BlockState state) {
		super(RedstoneContent.PROJECT_BENCH_ENTITY, pos, state);
	}

	@Override
	protected Component getDefaultName() {
		return Component.translatable(getBlockState().getBlock().getDescriptionId());
	}

	@Override
	protected NonNullList<ItemStack> getItems() {
		return items;
	}

	@Override
	protected void setItems(NonNullList<ItemStack> items) {
		this.items = items;
	}

	@Override
	public int getContainerSize() {
		return SIZE;
	}

	@Override
	protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
		return new ProjectBenchMenu(containerId, inventory, this);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
		ContainerHelper.loadAllItems(input, items);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		ContainerHelper.saveAllItems(output, items);
	}
}

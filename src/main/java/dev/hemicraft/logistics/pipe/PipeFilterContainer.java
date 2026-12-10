package dev.hemicraft.logistics.pipe;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * What a diamond or emerald pipe lets through. The entries are only pictures of items (ADR-0054). Until 1.10 they were real ones: those are
 * kept and given back to the next player who opens the filter, or dropped with the pipe.
 */
public final class PipeFilterContainer extends SimpleContainer {
	private static final Codec<List<ItemStack>> OWED = ItemStack.CODEC.listOf();

	private final BlockEntity owner;
	private final List<ItemStack> owed = new ArrayList<>();

	PipeFilterContainer(BlockEntity owner, int size) {
		super(size);
		this.owner = owner;
	}

	@Override
	public boolean stillValid(Player player) {
		return Container.stillValidBlockEntity(owner, player);
	}

	@Override
	public void setChanged() {
		super.setChanged();
		owner.setChanged();
	}

	void load(ValueInput input) {
		getItems().clear();
		owed.clear();
		ContainerHelper.loadAllItems(input.childOrEmpty("filters"), getItems());
		input.read("filter_owed", OWED).ifPresent(owed::addAll);
		input.child("filter").ifPresent(old -> {
			NonNullList<ItemStack> items = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
			ContainerHelper.loadAllItems(old, items);
			for (int i = 0; i < items.size(); i++) {
				if (!items.get(i).isEmpty()) {
					owed.add(items.get(i));
					getItems().set(i, items.get(i).copyWithCount(1));
				}
			}
		});
	}

	void save(ValueOutput output) {
		ContainerHelper.saveAllItems(output.child("filters"), getItems());
		if (!owed.isEmpty()) {
			output.store("filter_owed", OWED, List.copyOf(owed));
		}
	}

	void giveBack(Player player) {
		for (ItemStack stack : owed) {
			player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
		}
		if (!owed.isEmpty()) {
			owed.clear();
			owner.setChanged();
		}
	}

	void dropOwed(Level level, BlockPos pos) {
		owed.forEach(stack -> Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack));
		owed.clear();
	}
}

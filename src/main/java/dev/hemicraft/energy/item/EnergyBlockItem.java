package dev.hemicraft.energy.item;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;

/** Item of a storage block; keeps the energy of the broken block (the client tooltip shows it). */
public class EnergyBlockItem extends BlockItem {
	private final long capacity;

	public EnergyBlockItem(Block block, Properties properties, long capacity) {
		super(block, properties);
		this.capacity = capacity;
	}

	public long capacity() {
		return capacity;
	}
}

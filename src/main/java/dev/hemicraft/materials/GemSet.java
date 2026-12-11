package dev.hemicraft.materials;

import dev.hemicraft.core.registry.Reg;
import dev.hemicraft.core.registry.Tab;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.material.MapColor;

/** Gem: ore, deepslate ore, gem item and storage block (Project Red Exploration). */
public final class GemSet {
	private static final List<GemSet> ALL = new ArrayList<>();

	public final String id;
	public final Block ore;
	public final Block deepslateOre;
	public final Item gem;
	public final Block storageBlock;

	GemSet(String id, String name) {
		this.id = id;
		this.ore = Reg.block(id + "_ore", p -> new DropExperienceBlock(UniformInt.of(3, 7), p), MetalSet.oreProperties(),
			name + " Ore", Reg.BlockModel.CUSTOM, Tab.MATERIALS);
		this.deepslateOre = Reg.block("deepslate_" + id + "_ore", p -> new DropExperienceBlock(UniformInt.of(3, 7), p),
			MetalSet.deepslateOreProperties(), "Deepslate " + name + " Ore",
			Reg.BlockModel.CUSTOM, Tab.MATERIALS);
		this.gem = Reg.item(id, name, Reg.ItemModel.FLAT, Tab.MATERIALS);
		this.storageBlock = Reg.block(id + "_block", Block::new, MetalSet.storageProperties(MapColor.METAL).sound(BlockSoundSets.METAL),
			"Block of " + name, Reg.BlockModel.CUBE, Tab.MATERIALS);
		ALL.add(this);
	}

	public static List<GemSet> all() {
		return Collections.unmodifiableList(ALL);
	}
}

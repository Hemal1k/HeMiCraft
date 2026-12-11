package dev.hemicraft.materials;

import dev.hemicraft.core.registry.Reg;
import dev.hemicraft.core.registry.Tab;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import org.jspecify.annotations.Nullable;

/**
 * All registry entries that belong to one metal. Absent forms are {@code null} (e.g. vanilla metals only get dust
 * and plate). {@link #id} is the material name used in ids and in {@code c:} tags.
 */
public final class MetalSet {
	private static final List<MetalSet> ALL = new ArrayList<>();

	public final String id;
	public final boolean vanilla;
	public final @Nullable Block ore;
	public final @Nullable Block deepslateOre;
	public final @Nullable Block rawBlock;
	public final @Nullable Block storageBlock;
	public final @Nullable Item raw;
	public final @Nullable Item ingot;
	public final @Nullable Item nugget;
	public final @Nullable Item dust;
	public final @Nullable Item plate;
	public final @Nullable Item gear;
	/** Ore processing (ADR-0069): crushed and purified ore and tiny dust, for every metal mined from ore. */
	public final @Nullable Item crushed;
	public final @Nullable Item purified;
	public final @Nullable Item tinyDust;

	private MetalSet(Builder b) {
		this.id = b.id;
		this.vanilla = b.vanilla;
		String en = b.en;
		if (b.ore) {
			this.ore = Reg.block(id + "_ore", p -> new DropExperienceBlock(ConstantInt.of(0), p), oreProperties(),
				en + " Ore", Reg.BlockModel.CUSTOM, Tab.MATERIALS);
			this.deepslateOre = Reg.block("deepslate_" + id + "_ore", p -> new DropExperienceBlock(ConstantInt.of(0), p), deepslateOreProperties(),
				"Deepslate " + en + " Ore", Reg.BlockModel.CUSTOM, Tab.MATERIALS);
			this.raw = Reg.item("raw_" + id, "Raw " + en, Reg.ItemModel.FLAT, Tab.MATERIALS);
			this.rawBlock = Reg.block("raw_" + id + "_block", Block::new, storageProperties(MapColor.RAW_IRON),
				"Block of Raw " + en, Reg.BlockModel.CUBE, Tab.MATERIALS);
		} else {
			this.ore = null;
			this.deepslateOre = null;
			this.raw = null;
			this.rawBlock = null;
		}
		this.ingot = b.ingot ? Reg.item(id + "_ingot", en + " Ingot", Reg.ItemModel.FLAT, Tab.MATERIALS) : null;
		this.nugget = b.nugget ? Reg.item(id + "_nugget", en + " Nugget", Reg.ItemModel.FLAT, Tab.MATERIALS) : null;
		this.dust = b.dust ? Reg.item(id + "_dust", en + " Dust", Reg.ItemModel.FLAT, Tab.MATERIALS) : null;
		this.plate = b.plate ? Reg.item(id + "_plate", en + " Plate", Reg.ItemModel.FLAT, Tab.MATERIALS) : null;
		this.gear = b.gear ? Reg.item(id + "_gear", en + " Gear", Reg.ItemModel.FLAT, Tab.MATERIALS) : null;
		boolean mined = (b.ore || b.vanilla) && b.dust;
		this.crushed = mined ? Reg.item("crushed_" + id + "_ore", "Crushed " + en + " Ore", Reg.ItemModel.FLAT, Tab.MATERIALS) : null;
		this.purified = mined ? Reg.item("purified_" + id + "_ore", "Purified Crushed " + en + " Ore", Reg.ItemModel.FLAT, Tab.MATERIALS) : null;
		this.tinyDust = mined ? Reg.item("tiny_" + id + "_dust", "Tiny Pile of " + en + " Dust", Reg.ItemModel.FLAT, Tab.MATERIALS) : null;
		this.storageBlock = b.storageBlock ? Reg.block(id + "_block", Block::new, storageProperties(MapColor.METAL).sound(BlockSoundSets.METAL),
			"Block of " + en, Reg.BlockModel.CUBE, Tab.MATERIALS) : null;
		ALL.add(this);
	}

	public static List<MetalSet> all() {
		return Collections.unmodifiableList(ALL);
	}

	static BlockBehaviour.Properties oreProperties() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.STONE).instrument(NoteBlockInstrument.BASEDRUM)
			.requiresCorrectToolForDrops().strength(3.0F, 3.0F);
	}

	static BlockBehaviour.Properties deepslateOreProperties() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE).instrument(NoteBlockInstrument.BASEDRUM)
			.requiresCorrectToolForDrops().strength(4.5F, 3.0F).sound(BlockSoundSets.DEEPSLATE);
	}

	static BlockBehaviour.Properties storageProperties(MapColor color) {
		return BlockBehaviour.Properties.of().mapColor(color).instrument(NoteBlockInstrument.BASEDRUM)
			.requiresCorrectToolForDrops().strength(5.0F, 6.0F);
	}

	public static Builder builder(String id, String en) {
		return new Builder(id, en);
	}

	public static final class Builder {
		private final String id;
		private final String en;
		private boolean vanilla;
		private boolean ore;
		private boolean ingot;
		private boolean nugget;
		private boolean dust;
		private boolean plate;
		private boolean gear;
		private boolean storageBlock;

		private Builder(String id, String en) {
			this.id = id;
			this.en = en;
		}

		/** Ore + deepslate ore + raw item + raw block. */
		public Builder ore() {
			ore = true;
			return this;
		}

		/** Ingot + nugget + storage block. */
		public Builder ingotSet() {
			ingot = true;
			nugget = true;
			storageBlock = true;
			return this;
		}

		public Builder ingot() {
			ingot = true;
			return this;
		}

		public Builder storageBlock() {
			storageBlock = true;
			return this;
		}

		public Builder dust() {
			dust = true;
			return this;
		}

		public Builder plate() {
			plate = true;
			return this;
		}

		public Builder gear() {
			gear = true;
			return this;
		}

		/** Marks a vanilla metal: its ingot, nugget, ore and block come from vanilla. */
		public Builder vanilla() {
			vanilla = true;
			return this;
		}

		public MetalSet build() {
			return new MetalSet(this);
		}
	}
}

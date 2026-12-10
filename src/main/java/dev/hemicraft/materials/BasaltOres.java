package dev.hemicraft.materials;

import dev.hemicraft.core.registry.Reg;
import dev.hemicraft.core.registry.Tab;
import java.util.List;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * Ores in volcanic basalt, so that the ores inside volcanoes sit in the rock around them instead of showing grey stone: the
 * three gems, electrotine, gold and diamond. They drop and smelt like their stone ores.
 */
public final class BasaltOres {
	/** One ore: the block, the {@code c:ores/<material>} it belongs to, what it drops and its texture donor. */
	public record Ore(Block block, String material, Item drop, boolean electrotine, String donor, int[] palette) {
	}

	public static final Ore RUBY = gem(Materials.RUBY, "Ruby", GemPalettes.RUBY);
	public static final Ore SAPPHIRE = gem(Materials.SAPPHIRE, "Sapphire", GemPalettes.SAPPHIRE);
	public static final Ore PERIDOT = gem(Materials.PERIDOT, "Peridot", GemPalettes.PERIDOT);
	public static final Ore ELECTROTINE = new Ore(block("electrotine", "Electrotine", UniformInt.of(1, 5)), "electrotine",
		Materials.ELECTROTINE_DUST, true, "block/redstone_ore", GemPalettes.ELECTROTINE);
	public static final Ore GOLD = new Ore(block("gold", "Gold", ConstantInt.of(0)), "gold", Items.RAW_GOLD, false, "block/gold_ore", null);
	public static final Ore DIAMOND = new Ore(block("diamond", "Diamond", UniformInt.of(3, 7)), "diamond", Items.DIAMOND, false,
		"block/diamond_ore", null);

	private BasaltOres() {
	}

	public static List<Ore> all() {
		return List.of(RUBY, SAPPHIRE, PERIDOT, ELECTROTINE, GOLD, DIAMOND);
	}

	/** The ore of a gem set in basalt. */
	public static Block of(GemSet gem) {
		return gem == Materials.RUBY ? RUBY.block() : gem == Materials.SAPPHIRE ? SAPPHIRE.block() : PERIDOT.block();
	}

	static void init() {
		// the fields above register the blocks when this class loads
	}

	private static Ore gem(GemSet set, String name, int[] palette) {
		return new Ore(block(set.id, name, UniformInt.of(3, 7)), set.id, set.gem, false, "block/diamond_ore", palette);
	}

	private static Block block(String id, String name, IntProvider experience) {
		return Reg.block("volcanic_basalt_" + id + "_ore", p -> new DropExperienceBlock(experience, p),
			BlockBehaviour.Properties.ofFullCopy(Materials.BASALT).strength(3.5F, 10.0F), "Volcanic Basalt " + name + " Ore",
			Reg.BlockModel.CUBE, Tab.MATERIALS);
	}

	/** The colours of the ore spots; null keeps the donor's own. Shared with the texture generator. */
	public static final class GemPalettes {
		public static final int[] RUBY = {0x5a0010, 0xa3102a, 0xe8344c, 0xff9aa8};
		public static final int[] SAPPHIRE = {0x0a1a5a, 0x1a3ca8, 0x3a72e8, 0xa8c8ff};
		public static final int[] PERIDOT = {0x2a4a08, 0x4f8a14, 0x86c83a, 0xcdf59a};
		public static final int[] ELECTROTINE = {0x0a2a5a, 0x1a5ab0, 0x3aa0f0, 0xb0e8ff};

		private GemPalettes() {
		}
	}
}

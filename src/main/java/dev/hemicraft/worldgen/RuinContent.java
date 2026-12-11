package dev.hemicraft.worldgen;

import dev.hemicraft.core.registry.Reg;
import dev.hemicraft.core.registry.Tab;
import dev.hemicraft.materials.Materials;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** Blocks found in the ruins (ADR-0042). */
public final class RuinContent {
	public static final Block RUSTY_PLATING = Reg.block("rusty_plating", Block::new, metal(), "Rusty Plating", Reg.BlockModel.CUSTOM, Tab.MATERIALS);
	public static final Materials.StoneSet RUSTY_SET = new Materials.StoneSet("rusty_plating", RUSTY_PLATING, "Rusty Plating");
	/** A machine beyond repair; breaking it gives some of its parts. */
	public static final Block DERELICT_MACHINE = Reg.block("derelict_machine", Block::new, metal(), "Derelict Machine", Reg.BlockModel.CUBE,
		Tab.MATERIALS);

	private RuinContent() {
	}

	private static BlockBehaviour.Properties metal() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).requiresCorrectToolForDrops().strength(3.0F, 6.0F)
			.sound(BlockSoundSets.METAL);
	}

	public static void init() {
	}
}

package dev.hemicraft.datagen;

import dev.hemicraft.core.registry.Reg;
import dev.hemicraft.energy.EnergyContent;
import dev.hemicraft.energy.storage.StorageTier;
import dev.hemicraft.materials.GemSet;
import dev.hemicraft.materials.Materials;
import dev.hemicraft.worldgen.RuinContent;
import dev.hemicraft.materials.RubberWood;
import dev.hemicraft.materials.MetalSet;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricBlockLootSubProvider;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.ApplyBonusCount;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;

import team.reborn.energy.api.EnergyStorage;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/** Block loot tables. Every block not handled specially drops itself (slabs drop two when double). */
public final class HCBlockLootProvider extends FabricBlockLootSubProvider {
	public HCBlockLootProvider(FabricPackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
		super(output, registries);
	}

	@Override
	public void generate() {
		Set<Block> done = new HashSet<>();
		for (MetalSet set : MetalSet.all()) {
			if (set.ore != null && set.raw != null) {
				add(set.ore, createOreDrop(set.ore, set.raw));
				add(set.deepslateOre, createOreDrop(set.deepslateOre, set.raw));
				done.add(set.ore);
				done.add(set.deepslateOre);
			}
		}
		for (GemSet set : GemSet.all()) {
			add(set.ore, createOreDrop(set.ore, set.gem));
			add(set.deepslateOre, createOreDrop(set.deepslateOre, set.gem));
			done.add(set.ore);
			done.add(set.deepslateOre);
		}
		add(Materials.ELECTROTINE_ORE, electrotineOre(Materials.ELECTROTINE_ORE));
		add(Materials.DEEPSLATE_ELECTROTINE_ORE, electrotineOre(Materials.DEEPSLATE_ELECTROTINE_ORE));
		done.add(Materials.ELECTROTINE_ORE);
		done.add(Materials.DEEPSLATE_ELECTROTINE_ORE);
		for (dev.hemicraft.materials.BasaltOres.Ore ore : dev.hemicraft.materials.BasaltOres.all()) {
			add(ore.block(), ore.electrotine() ? electrotineOre(ore.block()) : createOreDrop(ore.block(), ore.drop()));
			done.add(ore.block());
		}

		add(Materials.RUBBER_LEAVES, createLeavesDrops(Materials.RUBBER_LEAVES, Materials.RUBBER_SAPLING, NORMAL_LEAVES_SAPLING_CHANCES));
		done.add(Materials.RUBBER_LEAVES);

		add(RubberWood.DOOR, createDoorTable(RubberWood.DOOR));
		done.add(RubberWood.DOOR);
		dropPottedContents(RubberWood.POTTED_SAPLING);
		done.add(RubberWood.POTTED_SAPLING);
		add(Materials.BASALT, createSingleItemTableWithSilkTouch(Materials.BASALT, Materials.BASALT_COBBLE));
		done.add(Materials.BASALT);

		// the whole machine comes away; it is repaired, ground or melted down (ADR-0067)
		dropSelf(RuinContent.DERELICT_MACHINE);
		done.add(RuinContent.DERELICT_MACHINE);

		for (StorageTier tier : StorageTier.values()) {
			Block block = EnergyContent.STORAGE.get(tier).block();
			add(block, keepEnergy(block));
			done.add(block);
		}

		for (Block block : Reg.blocks().keySet()) {
			if (done.contains(block) || block.getLootTable().isEmpty()) {
				continue;
			}
			if (block instanceof dev.hemicraft.logistics.pipe.AbstractPipeBlock) {
				add(block, pipe(block));
			} else if (block instanceof SlabBlock) {
				add(block, createSlabItemTable(block));
			} else {
				dropSelf(block);
			}
		}
	}

	/** Pipes drop themselves and, when one is fitted, their gate. */
	private LootTable.Builder pipe(Block block) {
		LootTable.Builder table = createSingleItemTable(block);
		for (dev.hemicraft.logistics.pipe.PipeGate gate : dev.hemicraft.logistics.pipe.PipeGate.values()) {
			if (gate != dev.hemicraft.logistics.pipe.PipeGate.NONE) {
				table.withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
					.add(LootItem.lootTableItem(dev.hemicraft.automation.AutomationContent.PIPE_GATE))
					.when(net.minecraft.world.level.storage.loot.predicates.MatchBlock.blockMatches(
						blocks, block,
						net.minecraft.advancements.predicates.StatePropertiesPredicate.Builder.properties()
							.hasProperty(dev.hemicraft.logistics.pipe.AbstractPipeBlock.GATE, gate))));
			}
		}
		return table;
	}

	/** Storage blocks keep their charge in the dropped item. */
	private LootTable.Builder keepEnergy(Block block) {
		return LootTable.lootTable().withPool(applyExplosionCondition(block, LootPool.lootPool()
			.setRolls(ContextIntProviders.exactly(1))
			.add(LootItem.lootTableItem(block)
				.apply(CopyComponentsFunction.copyComponentsFromBlockEntity(LootContextParams.BLOCK_ENTITY)
					.include(EnergyStorage.ENERGY_COMPONENT)))));
	}

	/** Like redstone ore: 4–5 dust, uniform fortune bonus. */
	private LootTable.Builder electrotineOre(Block block) {
		return createSilkTouchDispatchTable(block, applyExplosionDecay(block,
			LootItem.lootTableItem(Materials.ELECTROTINE_DUST)
				.apply(SetItemCountFunction.setCount(ContextIntProviders.between(4, 5)))
				.apply(ApplyBonusCount.addUniformBonusCount(enchantments.getOrThrow(Enchantments.FORTUNE)))));
	}
}

package dev.hemicraft.worldgen;

import dev.hemicraft.HeMiCraft;
import java.util.Set;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.NestedLootTable;

/** Industrial finds in the chests of vanilla structures where people once worked (ADR-0042). */
public final class VanillaLoot {
	public static final ResourceKey<LootTable> FINDS = ResourceKey.create(Registries.LOOT_TABLE, HeMiCraft.id("chests/finds"));
	/** The chest in the workshop of a village engineer. */
	public static final ResourceKey<LootTable> WORKSHOP = ResourceKey.create(Registries.LOOT_TABLE, HeMiCraft.id("chests/village_workshop"));
	private static final Set<ResourceKey<LootTable>> CHESTS = Set.of(BuiltInLootTables.ABANDONED_MINESHAFT, BuiltInLootTables.SIMPLE_DUNGEON,
		BuiltInLootTables.SHIPWRECK_SUPPLY, BuiltInLootTables.PILLAGER_OUTPOST, BuiltInLootTables.VILLAGE_TOOLSMITH,
		BuiltInLootTables.VILLAGE_WEAPONSMITH, BuiltInLootTables.STRONGHOLD_CORRIDOR);

	private VanillaLoot() {
	}

	public static void init() {
		LootTableEvents.MODIFY.register((key, table, source, registries) -> {
			if (CHESTS.contains(key) && source.isBuiltin()) {
				table.withPool(LootPool.lootPool().add(NestedLootTable.lootTableReference(registries.lookupOrThrow(Registries.LOOT_TABLE).getOrThrow(FINDS))));
			}
		});
	}
}

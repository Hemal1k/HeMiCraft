package dev.hemicraft.village;

import com.google.common.collect.ImmutableSet;
import dev.hemicraft.HeMiCraft;
import dev.hemicraft.core.config.CommonConfig;
import dev.hemicraft.mixin.PoiTypesInvoker;
import dev.hemicraft.mixin.StructureTemplatePoolAccessor;
import dev.hemicraft.redstone.RedstoneContent;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.trading.TradeSet;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;

/** A villager who works at a project bench and deals in parts, and the workshop villages build for them (ADR-0042). */
public final class Engineer {
	public static final String NAME = "entity.hemicraft.villager.engineer";
	public static final List<String> VILLAGES = List.of("plains", "desert", "savanna", "snowy", "taiga");
	public static final int LEVELS = 5;
	public static final ResourceKey<PoiType> JOB_SITE = ResourceKey.create(Registries.POINT_OF_INTEREST_TYPE, HeMiCraft.id("engineer"));
	private static final int WEIGHT = 5;

	private Engineer() {
	}

	public static ResourceKey<TradeSet> trades(int level) {
		return ResourceKey.create(Registries.TRADE_SET, HeMiCraft.id("engineer/level_" + level));
	}

	public static Identifier workshop(String village) {
		return HeMiCraft.id("village/" + village + "_workshop");
	}

	public static void init() {
		PoiTypesInvoker.hemicraft$register(BuiltInRegistries.POINT_OF_INTEREST_TYPE, JOB_SITE,
			Set.copyOf(RedstoneContent.PROJECT_BENCH.getStateDefinition().getPossibleStates()), 1, 1);
		Int2ObjectMap<ResourceKey<TradeSet>> trades = new Int2ObjectOpenHashMap<>();
		for (int level = 1; level <= LEVELS; level++) {
			trades.put(level, trades(level));
		}
		Registry.register(BuiltInRegistries.VILLAGER_PROFESSION, HeMiCraft.id("engineer"), new VillagerProfession(Component.translatable(NAME),
			site -> site.is(JOB_SITE), site -> site.is(JOB_SITE), ImmutableSet.of(), ImmutableSet.of(), SoundEvents.VILLAGER_WORK_TOOLSMITH, trades));
		ServerLifecycleEvents.SERVER_STARTING.register(Engineer::addWorkshops);
	}

	private static void addWorkshops(MinecraftServer server) {
		if (!CommonConfig.get().worldgen.villageWorkshops) {
			return;
		}
		Registry<StructureTemplatePool> pools = server.registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL);
		for (String village : VILLAGES) {
			pools.getOptional(Identifier.withDefaultNamespace("village/" + village + "/houses")).ifPresent(pool -> {
				StructurePoolElement house = StructurePoolElement.single(workshop(village).toString()).apply(StructureTemplatePool.Projection.RIGID);
				for (int i = 0; i < WEIGHT; i++) {
					((StructureTemplatePoolAccessor) pool).hemicraft$templates().add(house);
				}
			});
		}
	}
}

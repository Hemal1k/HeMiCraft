package dev.hemicraft.gametest;

import dev.hemicraft.HeMiCraft;
import dev.hemicraft.village.Engineer;
import dev.hemicraft.worldgen.RuinContent;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/** The industrial world (ADR-0042): finds in chests, derelict machines and the village engineer. */
public final class RuinsGameTest {
	private static boolean ours(ItemStack stack) {
		return BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals(HeMiCraft.MOD_ID);
	}

	@GameTest
	public void dungeonChestsHoldParts(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		// not the mineshaft: the experimental packs of the test server replace its table, and replaced tables are left alone
		LootTable table = level.getServer().reloadableRegistries().getLootTable(BuiltInLootTables.SIMPLE_DUNGEON);
		LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, helper.absoluteVec(Vec3.ZERO))
			.create(LootContextParamSets.CHEST);
		int found = 0;
		int vanilla = 0;
		for (int seed = 0; seed < 100; seed++) {
			List<ItemStack> items = table.getRandomItems(params, RandomSource.create(seed));
			found += items.stream().anyMatch(RuinsGameTest::ours) ? 1 : 0;
			vanilla += items.stream().anyMatch(stack -> !ours(stack)) ? 1 : 0;
		}
		helper.assertTrue(found > 20, "parts in only " + found + " of 100 chests");
		helper.assertTrue(vanilla > 90, "vanilla loot in only " + vanilla + " of 100 chests");
		helper.succeed();
	}

	/** ADR-0067: the machine comes away whole and can be repaired into a casing, ground or melted down. */
	@GameTest
	public void derelictMachineIsSalvage(GameTestHelper helper) {
		BlockPos pos = new BlockPos(1, 1, 1);
		List<ItemStack> items = Block.getDrops(RuinContent.DERELICT_MACHINE.defaultBlockState(), helper.getLevel(), helper.absolutePos(pos), null, null,
			new ItemStack(Items.IRON_PICKAXE));
		helper.assertTrue(items.size() == 1 && items.getFirst().is(RuinContent.DERELICT_MACHINE.asItem()), "drops itself: " + items);
		Set<String> uses = new HashSet<>();
		for (var holder : helper.getLevel().getServer().getRecipeManager().getRecipes()) {
			if (holder.value().placementInfo().ingredients().stream().anyMatch(ingredient -> ingredient.test(new ItemStack(RuinContent.DERELICT_MACHINE)))) {
				uses.add(holder.id().identifier().getPath());
			}
		}
		helper.assertTrue(uses.contains("machine_casing_from_derelict_machine") && uses.size() >= 3, "salvage recipes: " + uses);
		helper.succeed();
	}

	@GameTest
	public void engineerTradesOnEveryLevel(GameTestHelper helper) {
		helper.assertTrue(PoiTypes.forState(dev.hemicraft.redstone.RedstoneContent.PROJECT_BENCH.defaultBlockState())
			.filter(type -> type.is(Engineer.JOB_SITE)).isPresent(), "the project bench is no job site");
		for (int level = 1; level <= Engineer.LEVELS; level++) {
			Villager villager = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, new BlockPos(1, 1, 1));
			villager.setVillagerData(villager.getVillagerData()
				.withProfession(BuiltInRegistries.VILLAGER_PROFESSION.get(HeMiCraft.id("engineer")).orElseThrow()).withLevel(level));
			List<MerchantOffer> offers = villager.getOffers();
			helper.assertTrue(offers.size() == 2, "level " + level + " has " + offers.size() + " offers");
			for (MerchantOffer offer : offers) {
				helper.assertTrue(ours(offer.getResult()) != ours(offer.getCostA()), "not a trade of parts for emeralds: " + offer.getResult());
			}
			villager.discard();
		}
		helper.succeed();
	}

	@GameTest
	public void villagesKnowTheWorkshop(GameTestHelper helper) {
		var pools = helper.getLevel().registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL);
		for (String village : Engineer.VILLAGES) {
			List<StructurePoolElement> houses = pools.getValueOrThrow(net.minecraft.resources.ResourceKey.create(Registries.TEMPLATE_POOL,
				Identifier.withDefaultNamespace("village/" + village + "/houses"))).getShuffledTemplates(RandomSource.create(1));
			helper.assertTrue(houses.stream().anyMatch(house -> house.toString().contains(Engineer.workshop(village).toString())),
				"no workshop in " + village);
			helper.assertTrue(helper.getLevel().getServer().getStructureTemplateManager().get(Engineer.workshop(village)).isPresent(), "no template for " + village);
		}
		helper.succeed();
	}
}

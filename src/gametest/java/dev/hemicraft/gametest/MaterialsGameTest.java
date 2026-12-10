package dev.hemicraft.gametest;

import dev.hemicraft.worldgen.VolcanoKind;
import dev.hemicraft.HeMiCraft;
import dev.hemicraft.core.item.CoreItems;
import dev.hemicraft.core.item.WrenchItem;
import dev.hemicraft.materials.Materials;
import dev.hemicraft.materials.Resin;
import dev.hemicraft.materials.RubberLogBlock;
import dev.hemicraft.logistics.oil.OilContent;
import dev.hemicraft.worldgen.OilWellFeature;
import dev.hemicraft.worldgen.HCFeatures;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Phase 3: materials, worldgen data, treetap, wrench. */
public final class MaterialsGameTest {
	@GameTest
	public void registryContainsMaterials(GameTestHelper helper) {
		for (String id : List.of("tin_ingot", "bronze_ingot", "refined_iron_ingot", "ruby", "silicon", "sticky_resin", "rubber", "wrench",
				"treetap", "forge_hammer", "iron_gear", "copper_plate", "red_alloy_ingot")) {
			helper.assertTrue(BuiltInRegistries.ITEM.containsKey(HeMiCraft.id(id)), "missing item " + id);
		}
		for (String id : List.of("tin_ore", "deepslate_tin_ore", "electrotine_ore", "rubber_log", "rubber_sapling", "marble", "bronze_block")) {
			helper.assertTrue(BuiltInRegistries.BLOCK.containsKey(HeMiCraft.id(id)), "missing block " + id);
		}
		helper.succeed();
	}

	@GameTest
	public void placedFeaturesAreLoaded(GameTestHelper helper) {
		var placed = helper.getLevel().registryAccess().lookupOrThrow(Registries.PLACED_FEATURE);
		for (ResourceKey<PlacedFeature> key : List.of(HCFeatures.PLACED_ORE_TIN, HCFeatures.PLACED_ORE_SILVER, HCFeatures.PLACED_ORE_LEAD,
				HCFeatures.PLACED_ORE_URANIUM, HCFeatures.PLACED_ORE_ELECTROTINE, HCFeatures.PLACED_ORE_RUBY, HCFeatures.PLACED_ORE_SAPPHIRE,
				HCFeatures.PLACED_ORE_PERIDOT, HCFeatures.PLACED_ORE_MARBLE, HCFeatures.PLACED_RUBBER_TREE_COMMON,
				HCFeatures.PLACED_RUBBER_TREE_RARE, HCFeatures.PLACED_OIL_WELL)) {
			helper.assertTrue(placed.get(key).isPresent(), "missing placed feature " + key.identifier());
		}
		helper.succeed();
	}

	@GameTest
	public void oilWellFillsReservoirSeepAndPit(GameTestHelper helper) {
		// solid ground up to y 6, the pit on top of it
		for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 7, 6, 7)) {
			helper.setBlock(pos, Blocks.DIRT);
		}
		BlockPos center = new BlockPos(4, 1, 4);
		BlockPos absolute = helper.absolutePos(center);
		OilWellFeature.generate(helper.getLevel(), net.minecraft.util.RandomSource.create(7), absolute, 1, absolute.getY() + 5);
		helper.assertBlockPresent(OilContent.OIL.block(), center);
		int pit = 0;
		for (BlockPos pos : BlockPos.betweenClosed(1, 6, 1, 7, 6, 7)) {
			pit += helper.getBlockState(pos).is(OilContent.OIL.block()) ? 1 : 0;
		}
		helper.assertTrue(pit >= 3, "a tar pit of at least 3 blocks at the surface, found " + pit);
		for (BlockPos pos : BlockPos.betweenClosed(0, 7, 0, 7, 8, 7)) {
			helper.assertBlockNotPresent(OilContent.OIL.block(), pos.immutable());
		}
		helper.succeed();
	}

	@GameTest
	public void mapTeleportNeverLandsInRock(GameTestHelper helper) {
		for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 4, 7, 4)) {
			helper.setBlock(pos, Blocks.STONE);
		}
		helper.setBlock(new BlockPos(2, 3, 2), Blocks.AIR);
		helper.setBlock(new BlockPos(2, 4, 2), Blocks.AIR);
		BlockPos rock = helper.absolutePos(new BlockPos(2, 5, 2));
		int y = dev.hemicraft.core.MapTeleport.spot(helper.getLevel(), rock.getX(), rock.getY(), rock.getZ(), true);
		helper.assertValueEqual(y, helper.absolutePos(new BlockPos(2, 3, 2)).getY(), "underground: the cave below, not the rock");
		helper.succeed();
	}

	@GameTest
	public void treetapExtractsResin(GameTestHelper helper) {
		BlockPos pos = new BlockPos(1, 1, 1);
		helper.setBlock(pos, Materials.RUBBER_LOG.defaultBlockState().setValue(RubberLogBlock.RESIN, Resin.WET)
			.setValue(RubberLogBlock.FACING, Direction.NORTH));
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);

		// Wrong face does nothing.
		helper.assertValueEqual(use(helper, player, new ItemStack(Materials.TREETAP), pos, Direction.EAST), InteractionResult.PASS, "wrong face");
		helper.assertTrue(use(helper, player, new ItemStack(Materials.TREETAP), pos, Direction.NORTH).consumesAction(), "spot face");
		helper.assertBlockState(pos, state -> state.getValue(RubberLogBlock.RESIN) == Resin.DRY,
			state -> net.minecraft.network.chat.Component.literal("spot should be dry, was " + state));
		helper.assertItemEntityPresent(Materials.RESIN, pos, 2.0);
		// A dry spot gives nothing.
		helper.assertValueEqual(use(helper, player, new ItemStack(Materials.TREETAP), pos, Direction.NORTH), InteractionResult.PASS, "dry spot");
		helper.succeed();
	}

	@GameTest
	public void wrenchRotatesBlocks(GameTestHelper helper) {
		BlockPos pos = new BlockPos(1, 1, 1);
		helper.setBlock(pos, Blocks.OBSERVER.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH));
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		use(helper, player, new ItemStack(CoreItems.WRENCH), pos, Direction.UP);
		helper.assertValueEqual(helper.getBlockState(pos).getValue(BlockStateProperties.FACING), Direction.UP, "observer facing");

		// Blocks outside our namespace and the tag are left alone.
		BlockPos stairs = new BlockPos(2, 1, 1);
		helper.setBlock(stairs, Blocks.OAK_STAIRS);
		helper.assertValueEqual(use(helper, player, new ItemStack(CoreItems.WRENCH), stairs, Direction.UP), InteractionResult.PASS, "oak stairs");

		// Pure rule: full facing flips when clicking the face it already points at; pillars cycle axes.
		BlockState up = Blocks.OBSERVER.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP);
		helper.assertValueEqual(WrenchItem.rotate(up, Direction.UP).getValue(BlockStateProperties.FACING), Direction.DOWN, "flip");
		BlockState log = Materials.RUBBER_LOG.defaultBlockState();
		helper.assertValueEqual(WrenchItem.rotate(log, Direction.UP).getValue(BlockStateProperties.AXIS), Direction.Axis.Z, "axis cycle");
		BlockPos spot = new BlockPos(3, 1, 1);
		helper.setBlock(spot, log.setValue(RubberLogBlock.RESIN, Resin.WET));
		helper.assertValueEqual(use(helper, player, new ItemStack(CoreItems.WRENCH), spot, Direction.UP), InteractionResult.PASS, "resin log");
		helper.succeed();
	}

	@GameTest(skyAccess = true)
	public void rubberSaplingGrowsTree(GameTestHelper helper) {
		BlockPos soil = new BlockPos(3, 0, 3);
		BlockPos sapling = soil.above();
		helper.setBlock(soil, Blocks.DIRT);
		helper.setBlock(sapling, Materials.RUBBER_SAPLING);
		SaplingBlock block = (SaplingBlock) Materials.RUBBER_SAPLING;
		for (int i = 0; i < 2; i++) {
			BlockPos abs = helper.absolutePos(sapling);
			BlockState state = helper.getLevel().getBlockState(abs);
			if (state.is(Materials.RUBBER_SAPLING)) {
				block.advanceTree(helper.getLevel(), abs, state, helper.getLevel().getRandom());
			}
		}
		helper.assertBlockPresent(Materials.RUBBER_LOG, sapling);
		helper.succeed();
	}

	private static InteractionResult use(GameTestHelper helper, Player player, ItemStack stack, BlockPos relative, Direction face) {
		BlockPos abs = helper.absolutePos(relative);
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs).relative(face, 0.5), face, abs, false);
		return stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
	}

	/** ADR-0036: the volcano is a registered structure with its own placement. */
	@GameTest
	public void volcanoStructureIsLoaded(GameTestHelper helper) {
		var access = helper.getLevel().registryAccess();
		for (VolcanoKind kind : VolcanoKind.values()) {
			helper.assertTrue(access.lookupOrThrow(Registries.STRUCTURE).get(HCFeatures.volcano(kind)).isPresent(), kind.getSerializedName());
		}
		helper.assertTrue(access.lookupOrThrow(Registries.STRUCTURE_SET).get(HCFeatures.VOLCANOES).isPresent(), "volcano structure set");
		helper.succeed();
	}

	/** ADR-0034: a room in a marble shell, and nothing where water is near. */
	@GameTest
	public void marbleCaveHollowsStoneAndAvoidsWater(GameTestHelper helper) {
		BlockPos center = new BlockPos(4, 5, 4);
		for (int x = -1; x <= 9; x++) {
			for (int y = 1; y <= 9; y++) {
				for (int z = -1; z <= 9; z++) {
					helper.setBlock(new BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.STONE);
				}
			}
		}
		helper.assertTrue(dev.hemicraft.worldgen.MarbleCaveFeature.generate(helper.getLevel(), helper.absolutePos(center), 3, 2, 3),
			"cave generated");
		helper.assertTrue(helper.getBlockState(center).isAir(), "room is hollow");
		helper.assertBlockPresent(Materials.MARBLE, center.east(4));
		helper.assertBlockPresent(Materials.MARBLE, center.below(2));
		helper.setBlock(center.east(5), net.minecraft.world.level.block.Blocks.WATER);
		helper.assertFalse(dev.hemicraft.worldgen.MarbleCaveFeature.generate(helper.getLevel(), helper.absolutePos(center), 3, 2, 3),
			"water next to the shell stops it");
		helper.succeed();
	}
}

package dev.hemicraft.gametest;

import dev.hemicraft.tools.ElectricToolItem;
import dev.hemicraft.tools.ElectricWrenchItem;
import dev.hemicraft.tools.NanoSaberItem;
import dev.hemicraft.tools.ScannerItem;
import dev.hemicraft.tools.ToolsContent;
import java.util.Map;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Phase 9 electric tools (ADR-0020). */
public final class ToolsGameTest {
	private static ItemStack charged(ElectricToolItem item) {
		return item.charge(new ItemStack(item));
	}

	@GameTest
	public void drillSpeedAndHarvestNeedEnergy(GameTestHelper helper) {
		ItemStack drill = charged(ToolsContent.MINING_DRILL);
		ItemStack empty = new ItemStack(ToolsContent.MINING_DRILL);
		BlockState stone = Blocks.STONE.defaultBlockState();
		helper.assertValueEqual(drill.getDestroySpeed(stone), 8.0F, "charged drill speed on stone");
		helper.assertValueEqual(drill.getDestroySpeed(Blocks.DIRT.defaultBlockState()), 8.0F, "charged drill speed on dirt");
		helper.assertValueEqual(empty.getDestroySpeed(stone), 1.0F, "empty drill speed");
		helper.assertTrue(drill.isCorrectToolForDrops(Blocks.IRON_ORE.defaultBlockState()), "drill harvests iron ore");
		helper.assertFalse(empty.isCorrectToolForDrops(Blocks.IRON_ORE.defaultBlockState()), "empty drill harvests nothing");
		helper.assertFalse(drill.isCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState()), "iron-level drill and obsidian");
		helper.assertTrue(charged(ToolsContent.DIAMOND_DRILL).isCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState()),
			"diamond drill harvests obsidian");
		helper.succeed();
	}

	@GameTest
	public void drillSpendsEnergyPerBlock(GameTestHelper helper) {
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		ItemStack drill = charged(ToolsContent.MINING_DRILL);
		BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
		ToolsContent.MINING_DRILL.mineBlock(drill, helper.getLevel(), Blocks.STONE.defaultBlockState(), pos, player);
		helper.assertValueEqual(ToolsContent.MINING_DRILL.getStoredEnergy(drill), 30_000L - 50L, "energy after one block");
		helper.succeed();
	}

	@GameTest
	public void chainsawShearsSheep(GameTestHelper helper) {
		Sheep sheep = helper.spawn(EntityTypes.SHEEP, new BlockPos(1, 1, 1));
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		ItemStack saw = charged(ToolsContent.CHAINSAW);
		player.setItemInHand(InteractionHand.MAIN_HAND, saw);
		InteractionResult result = saw.interactLivingEntity(player, sheep, InteractionHand.MAIN_HAND);
		helper.assertTrue(result.consumesAction(), "chainsaw used on the sheep");
		helper.assertTrue(sheep.isSheared(), "sheep sheared");
		helper.assertValueEqual(ToolsContent.CHAINSAW.getStoredEnergy(saw), 30_000L - 50L, "energy after shearing");
		helper.succeed();
	}

	@GameTest
	public void nanoSaberSwitchesAndDrains(GameTestHelper helper) {
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		ItemStack empty = new ItemStack(ToolsContent.NANO_SABER);
		player.setItemInHand(InteractionHand.MAIN_HAND, empty);
		ToolsContent.NANO_SABER.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
		helper.assertFalse(NanoSaberItem.isActive(empty), "an empty saber stays off");
		ItemStack saber = charged(ToolsContent.NANO_SABER);
		player.setItemInHand(InteractionHand.MAIN_HAND, saber);
		helper.assertValueEqual(damage(saber), (double) (NanoSaberItem.IDLE_DAMAGE - 1), "damage modifier off");
		ToolsContent.NANO_SABER.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
		helper.assertTrue(NanoSaberItem.isActive(saber), "saber on");
		helper.assertValueEqual(damage(saber), (double) (NanoSaberItem.ACTIVE_DAMAGE - 1), "damage modifier on");
		helper.assertTrue(saber.hasFoil(), "an active saber glows");
		ToolsContent.NANO_SABER.inventoryTick(saber, helper.getLevel(), player, EquipmentSlot.MAINHAND);
		helper.assertValueEqual(ToolsContent.NANO_SABER.getStoredEnergy(saber), 160_000L - NanoSaberItem.DRAIN, "drain per tick");
		Sheep target = helper.spawn(EntityTypes.SHEEP, new BlockPos(1, 1, 1));
		ToolsContent.NANO_SABER.hurtEnemy(saber, target, player);
		helper.assertValueEqual(ToolsContent.NANO_SABER.getStoredEnergy(saber), 160_000L - NanoSaberItem.DRAIN - 100L, "energy per hit");
		ToolsContent.NANO_SABER.inventoryTick(saber, helper.getLevel(), player, null);
		helper.assertFalse(NanoSaberItem.isActive(saber), "put away: off");
		helper.assertValueEqual(damage(saber), (double) (NanoSaberItem.IDLE_DAMAGE - 1), "damage modifier off again");
		helper.succeed();
	}

	private static double damage(ItemStack stack) {
		return stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).modifiers().stream()
			.filter(entry -> entry.attribute().equals(Attributes.ATTACK_DAMAGE)).mapToDouble(entry -> entry.modifier().amount()).sum();
	}

	@GameTest
	public void electricWrenchRotatesForEnergy(GameTestHelper helper) {
		BlockPos rel = new BlockPos(1, 1, 1);
		helper.setBlock(rel, Blocks.OBSERVER.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH));
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		ItemStack empty = new ItemStack(ToolsContent.ELECTRIC_WRENCH);
		helper.assertValueEqual(use(helper, player, empty, rel, Direction.UP), InteractionResult.PASS, "empty wrench");
		ItemStack wrench = ToolsContent.ELECTRIC_WRENCH.charge(new ItemStack(ToolsContent.ELECTRIC_WRENCH));
		use(helper, player, wrench, rel, Direction.UP);
		helper.assertValueEqual(helper.getBlockState(rel).getValue(BlockStateProperties.FACING), Direction.UP, "observer facing");
		helper.assertValueEqual(ToolsContent.ELECTRIC_WRENCH.getStoredEnergy(wrench), 12_000L - ElectricWrenchItem.COST, "energy");
		helper.succeed();
	}

	@GameTest
	public void scannerCountsOresBelow(GameTestHelper helper) {
		BlockPos top = new BlockPos(2, 4, 2);
		for (int i = 1; i <= 3; i++) {
			helper.setBlock(top.below(i), Blocks.DEEPSLATE_EMERALD_ORE);
		}
		helper.setBlock(top.below(2).east(), Blocks.DEEPSLATE_EMERALD_ORE);
		Map<Block, Integer> ores = ScannerItem.scan(helper.getLevel(), helper.absolutePos(top), 2);
		helper.assertValueEqual(ores.getOrDefault(Blocks.DEEPSLATE_EMERALD_ORE, 0), 4, "emerald ore in the column");
		helper.succeed();
	}

	private static InteractionResult use(GameTestHelper helper, Player player, ItemStack stack, BlockPos relative, Direction face) {
		BlockPos abs = helper.absolutePos(relative);
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs).relative(face, 0.5), face, abs, false);
		return stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
	}
}

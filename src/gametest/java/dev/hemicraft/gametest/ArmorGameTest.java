package dev.hemicraft.gametest;

import dev.hemicraft.energy.item.ElectricItem;
import dev.hemicraft.tools.ElectricArmorItem;
import dev.hemicraft.tools.JetpackItem;
import dev.hemicraft.tools.ToolsContent;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.GameType;

/** Phase 9 electric armour, packs and jetpack (ADR-0021). */
public final class ArmorGameTest {
	private static <I extends Item & ElectricItem> ItemStack charged(I item) {
		return item.charge(new ItemStack(item));
	}

	@GameTest
	public void armorPointsNeedEnergy(GameTestHelper helper) {
		ItemStack charged = charged(ToolsContent.NANO_CHESTPLATE);
		ItemStack empty = new ItemStack(ToolsContent.NANO_CHESTPLATE);
		ToolsContent.NANO_CHESTPLATE.syncAttributes(charged);
		ToolsContent.NANO_CHESTPLATE.syncAttributes(empty);
		helper.assertFalse(charged.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).modifiers().isEmpty(),
			"charged nano chestplate has armour");
		helper.assertTrue(empty.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).modifiers().isEmpty(),
			"empty nano chestplate has none");
		helper.succeed();
	}

	@GameTest
	public void hitDrainsWornPiece(GameTestHelper helper) {
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		ItemStack chest = charged(ToolsContent.NANO_CHESTPLATE);
		zombie.setItemSlot(EquipmentSlot.CHEST, chest);
		zombie.hurtServer(helper.getLevel(), helper.getLevel().damageSources().cactus(), 4.0F);
		ItemStack worn = zombie.getItemBySlot(EquipmentSlot.CHEST);
		helper.assertValueEqual(ToolsContent.NANO_CHESTPLATE.getStoredEnergy(worn), 1_000_000L - Math.round(4 * 0.4 * 5_000),
			"nano chestplate energy after a 4 point hit");
		helper.succeed();
	}

	@GameTest
	public void poweredBootsCancelFallDamage(GameTestHelper helper) {
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		zombie.setItemSlot(EquipmentSlot.FEET, charged(ToolsContent.NANO_BOOTS));
		float health = zombie.getHealth();
		zombie.hurtServer(helper.getLevel(), helper.getLevel().damageSources().fall(), 6.0F);
		helper.assertValueEqual(zombie.getHealth(), health, "health after the fall");
		helper.assertValueEqual(ToolsContent.NANO_BOOTS.getStoredEnergy(zombie.getItemBySlot(EquipmentSlot.FEET)),
			1_000_000L - 6 * 5_000, "boot energy");
		helper.succeed();
	}

	@GameTest
	public void fullQuantumSuitAbsorbsHits(GameTestHelper helper) {
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		zombie.setItemSlot(EquipmentSlot.HEAD, charged(ToolsContent.QUANTUM_HELMET));
		zombie.setItemSlot(EquipmentSlot.CHEST, charged(ToolsContent.QUANTUM_CHESTPLATE));
		zombie.setItemSlot(EquipmentSlot.LEGS, charged(ToolsContent.QUANTUM_LEGGINGS));
		zombie.setItemSlot(EquipmentSlot.FEET, charged(ToolsContent.QUANTUM_BOOTS));
		float health = zombie.getHealth();
		zombie.hurtServer(helper.getLevel(), helper.getLevel().damageSources().cactus(), 10.0F);
		helper.assertValueEqual(zombie.getHealth(), health, "health after a 10 point hit");
		ElectricArmorItem chest = ToolsContent.QUANTUM_CHESTPLATE;
		helper.assertValueEqual(chest.getStoredEnergy(zombie.getItemBySlot(EquipmentSlot.CHEST)), 10_000_000L - 10 * 8_000,
			"chestplate paid its 40 % share");
		helper.succeed();
	}

	@GameTest
	public void batpackChargesHeldTool(GameTestHelper helper) {
		ItemStack pack = charged(ToolsContent.BATPACK);
		ItemStack drill = new ItemStack(ToolsContent.MINING_DRILL);
		ToolsContent.BATPACK.chargeHeld(pack, drill);
		helper.assertValueEqual(ToolsContent.MINING_DRILL.getStoredEnergy(drill), 32L, "one LV packet into the drill");
		helper.assertValueEqual(ToolsContent.BATPACK.getStoredEnergy(pack), 60_000L - 32L, "pack energy");
		ItemStack battery = new ItemStack(dev.hemicraft.energy.EnergyContent.RE_BATTERY);
		ToolsContent.BATPACK.chargeHeld(pack, battery);
		helper.assertValueEqual(dev.hemicraft.energy.EnergyContent.RE_BATTERY.getStoredEnergy(battery), 0L, "batteries are skipped");
		helper.succeed();
	}

	@GameTest
	public void jetpackNeedsChargeAndJump(GameTestHelper helper) {
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ToolsContent.JETPACK));
		helper.assertFalse(JetpackItem.thrusting(player, true), "empty jetpack");
		player.setItemSlot(EquipmentSlot.CHEST, charged(ToolsContent.JETPACK));
		helper.assertTrue(JetpackItem.thrusting(player, true), "charged jetpack with jump");
		helper.assertFalse(JetpackItem.thrusting(player, false), "charged jetpack without jump");
		helper.succeed();
	}

	@GameTest
	public void quantumHelmetEatsTinCans(GameTestHelper helper) {
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		ItemStack helmet = charged(ToolsContent.QUANTUM_HELMET);
		player.setItemSlot(EquipmentSlot.HEAD, helmet);
		player.getInventory().add(new ItemStack(dev.hemicraft.processing.ProcessingContent.FILLED_TIN_CAN, 3));
		player.getFoodData().setFoodLevel(20);
		ToolsContent.QUANTUM_HELMET.inventoryTick(helmet, helper.getLevel(), player, EquipmentSlot.HEAD);
		helper.assertValueEqual(player.getInventory().countItem(dev.hemicraft.processing.ProcessingContent.FILLED_TIN_CAN), 3,
			"no can eaten while full");
		player.getFoodData().setFoodLevel(10);
		ToolsContent.QUANTUM_HELMET.inventoryTick(helmet, helper.getLevel(), player, EquipmentSlot.HEAD);
		helper.assertValueEqual(player.getFoodData().getFoodLevel(), 12, "food level after one can");
		helper.assertValueEqual(player.getInventory().countItem(dev.hemicraft.processing.ProcessingContent.FILLED_TIN_CAN), 2, "cans left");
		helper.assertValueEqual(player.getInventory().countItem(dev.hemicraft.processing.ProcessingContent.TIN_CAN), 1, "empty can back");
		helper.succeed();
	}
}

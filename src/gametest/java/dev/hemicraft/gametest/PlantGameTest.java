package dev.hemicraft.gametest;

import dev.hemicraft.api.energy.EnergyApi;
import dev.hemicraft.materials.Materials;
import dev.hemicraft.processing.ProcessingContent;
import dev.hemicraft.processing.plant.PlantBlockEntity;
import dev.hemicraft.processing.plant.PlantContent;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** The industrial plant (ADR-0060). */
public final class PlantGameTest {
	private static final BlockPos MIDDLE = new BlockPos(3, 3, 4);
	private static final BlockPos FRONT = MIDDLE.north();
	private static final BlockPos PORT = MIDDLE.above();

	private static PlantBlockEntity plant(GameTestHelper helper, Block core) {
		helper.setBlock(FRONT, PlantContent.PLANT.block());
		helper.setBlock(MIDDLE, core);
		return helper.getBlockEntity(FRONT, PlantBlockEntity.class);
	}

	private static void walls(GameTestHelper helper) {
		for (BlockPos pos : BlockPos.betweenClosed(MIDDLE.offset(-1, -1, -1), MIDDLE.offset(1, 1, 1))) {
			int distance = pos.distManhattan(MIDDLE);
			if (distance > 0 && !pos.equals(FRONT)) {
				helper.setBlock(pos, distance > 1 ? ProcessingContent.MACHINE_CASING : pos.equals(PORT) ? PlantContent.PORT : Blocks.GLASS);
			}
		}
	}

	@GameTest(maxTicks = 300)
	public void maceratesThroughPort(GameTestHelper helper) {
		PlantBlockEntity plant = plant(helper, ProcessingContent.macerator().block());
		walls(helper);
		helper.assertTrue(plant.check(helper.getLevel()), Component.literal("complete"));
		BlockPos port = helper.absolutePos(PORT);
		var items = ItemStorage.SIDED.find(helper.getLevel(), port, Direction.UP);
		helper.assertTrue(EnergyApi.SINK.find(helper.getLevel(), port, Direction.UP) != null, Component.literal("energy through the port"));
		try (Transaction transaction = Transaction.openOuter()) {
			helper.assertValueEqual(items.insert(ItemVariant.of(Items.FEATHER), 1, transaction), 0L, Component.literal("feathers"));
			helper.assertValueEqual(items.insert(ItemVariant.of(Items.RAW_IRON), 16, transaction), 16L, Component.literal("raw iron"));
			transaction.commit();
		}
		helper.onEachTick(() -> plant.energy().generate(plant.energy().capacity()));
		Item dust = Materials.IRON.crushed;
		helper.succeedWhen(() -> helper.assertValueEqual(plant.countItem(dust), 48, Component.literal("three crushed ores each")));
	}

	@GameTest(maxTicks = 100)
	public void needsWalls(GameTestHelper helper) {
		PlantBlockEntity plant = plant(helper, ProcessingContent.ELECTRIC_FURNACE.block());
		walls(helper);
		helper.setBlock(MIDDLE.offset(1, 1, 1), Blocks.AIR);
		plant.setItem(ProcessingContent.INPUT_SLOT, new ItemStack(Items.RAW_IRON, 16));
		helper.onEachTick(() -> plant.energy().generate(plant.energy().capacity()));
		helper.runAtTickTime(40, () -> {
			helper.assertFalse(plant.complete(), Component.literal("a corner is missing"));
			helper.assertTrue(ItemStorage.SIDED.find(helper.getLevel(), helper.absolutePos(PORT), Direction.UP) == null, Component.literal("port is closed"));
			helper.setBlock(MIDDLE.offset(1, 1, 1), ProcessingContent.MACHINE_CASING);
		});
		helper.runAtTickTime(80, () -> {
			helper.assertTrue(plant.complete(), Component.literal("complete again"));
			helper.assertValueEqual(plant.getItem(ProcessingContent.INPUT_SLOT).getCount(), 16, Component.literal("still smelting"));
			helper.succeed();
		});
	}

	@GameTest
	public void buildsItself(GameTestHelper helper) {
		PlantBlockEntity plant = plant(helper, ProcessingContent.compressor().block());
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		player.getInventory().add(new ItemStack(ProcessingContent.MACHINE_CASING, 30));
		player.getInventory().add(new ItemStack(Items.GLASS, 10));
		player.getInventory().add(new ItemStack(PlantContent.PORT, 2));
		helper.useBlock(FRONT, player);
		helper.assertTrue(plant.complete(), Component.literal("built from the inventory"));
		helper.assertValueEqual(player.getInventory().countItem(ProcessingContent.MACHINE_CASING.asItem()), 10, Component.literal("casings left"));
		helper.assertValueEqual(player.getInventory().countItem(PlantContent.PORT.asItem()), 0, Component.literal("ports left"));
		helper.assertValueEqual(player.getInventory().countItem(Items.GLASS), 7, Component.literal("glass left"));
		helper.succeed();
	}
}

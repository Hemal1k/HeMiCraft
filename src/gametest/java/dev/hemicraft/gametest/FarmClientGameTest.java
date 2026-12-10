package dev.hemicraft.gametest;

import dev.hemicraft.client.screen.MachineScreen;
import dev.hemicraft.logistics.LogisticsContent;
import dev.hemicraft.machine.MachineBlockEntity;
import dev.hemicraft.materials.Materials;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmlandBlock;

/** A field with the farming machine in its middle; screenshots {@code farm} and {@code farm_screen}. */
public final class FarmClientGameTest implements FabricClientGameTest {
	@Override
	@SuppressWarnings("try")
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			context.waitFor(client -> client.level != null && client.player != null);
			BlockPos machine = singleplayer.getServer().computeOnServer(server -> {
				ServerLevel level = server.overworld();
				BlockPos pos = server.getPlayerList().getPlayers().getFirst().blockPosition().offset(0, 0, 8);
				level.setBlockAndUpdate(pos.below(), Blocks.WATER.defaultBlockState());
				CropBlock[] crops = {(CropBlock) Blocks.WHEAT, (CropBlock) Blocks.CARROTS, (CropBlock) Blocks.BEETROOTS};
				for (int x = -4; x <= 4; x++) {
					for (int z = -4; z <= 4; z++) {
						if (x != 0 || z != 0) {
							CropBlock crop = crops[(x + 4) / 3];
							level.setBlockAndUpdate(pos.offset(x, -1, z), Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 7));
							level.setBlockAndUpdate(pos.offset(x, 0, z), crop.getStateForAge((x * x + 3 * z * z) % 5 == 0 ? crop.getMaxAge() - 1 : crop.getMaxAge()));
						}
					}
				}
				level.setBlockAndUpdate(pos, LogisticsContent.FARMING_MACHINE.block().defaultBlockState());
				MachineBlockEntity entity = (MachineBlockEntity) level.getBlockEntity(pos);
				entity.energy().generate(4000);
				entity.setItem(0, new ItemStack(Items.WHEAT_SEEDS, 12));
				entity.setItem(1, new ItemStack(Items.CARROT, 16));
				entity.setItem(2, new ItemStack(Materials.RUBBER_SAPLING, 4));
				return pos;
			});
			singleplayer.getServer().runCommand("gamemode creative @a");
			singleplayer.getServer().runCommand("tp @a " + (machine.getX() + 0.5) + " " + (machine.getY() + 2) + " " + (machine.getZ() - 7) + " 0 28");
			context.waitTicks(150);
			SetupClientGameTest.shot(context, "farm");
			singleplayer.getServer().runCommand("tp @a " + (machine.getX() + 0.5) + " " + machine.getY() + " " + (machine.getZ() - 2) + " 0 30");
			context.waitTicks(20);
			context.getInput().pressKey(options -> options.keyUse);
			context.waitForScreen(MachineScreen.class);
			context.getInput().setCursorPos(5, 200);
			context.waitTicks(10);
			SetupClientGameTest.shot(context, "farm_screen");
			context.setScreen(() -> null);
		}
	}
}

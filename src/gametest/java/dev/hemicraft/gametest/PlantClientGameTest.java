package dev.hemicraft.gametest;

import dev.hemicraft.client.screen.MachineScreen;
import dev.hemicraft.energy.EnergyContent;
import dev.hemicraft.energy.cable.CableType;
import dev.hemicraft.machine.MachineBlockEntity;
import dev.hemicraft.processing.ProcessingContent;
import dev.hemicraft.processing.plant.PlantContent;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/** A working industrial plant; screenshots {@code plant} and {@code plant_screen}. */
public final class PlantClientGameTest implements FabricClientGameTest {
	@Override
	@SuppressWarnings("try")
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			context.waitFor(client -> client.level != null && client.player != null);
			BlockPos front = singleplayer.getServer().computeOnServer(server -> {
				ServerLevel level = server.overworld();
				BlockPos middle = server.getPlayerList().getPlayers().getFirst().blockPosition().offset(0, 1, 8);
				for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-1, -1, -1), middle.offset(1, 1, 1))) {
					int distance = pos.distManhattan(middle);
					level.setBlockAndUpdate(pos, (distance > 1 ? ProcessingContent.MACHINE_CASING : distance == 0 ? ProcessingContent.macerator().block()
						: pos.equals(middle.above()) ? Blocks.GLASS : PlantContent.PORT).defaultBlockState());
				}
				level.setBlockAndUpdate(middle.north(), PlantContent.PLANT.block().defaultBlockState());
				level.setBlockAndUpdate(middle.west(2), Blocks.CHEST.defaultBlockState());
				level.setBlockAndUpdate(middle.east(2), EnergyContent.CABLES.get(CableType.GLASS_FIBRE).defaultBlockState());
				level.setBlockAndUpdate(middle.east(3), EnergyContent.CABLES.get(CableType.GLASS_FIBRE).defaultBlockState());
				MachineBlockEntity plant = (MachineBlockEntity) level.getBlockEntity(middle.north());
				plant.energy().generate(50_000);
				plant.setItem(ProcessingContent.INPUT_SLOT, new ItemStack(Items.RAW_GOLD, 64));
				return middle.north();
			});
			singleplayer.getServer().runCommand("gamerule send_command_feedback false");
			singleplayer.getServer().runCommand("gamemode spectator @a");
			singleplayer.getServer().runCommand("tp @a " + (front.getX() + 4) + " " + (front.getY() + 1.2) + " " + (front.getZ() - 3) + " 40 25");
			context.waitTicks(150);
			SetupClientGameTest.shot(context, "plant");
			singleplayer.getServer().runCommand("gamemode creative @a");
			singleplayer.getServer().runCommand("tp @a " + (front.getX() + 0.5) + " " + (front.getY() - 1) + " " + (front.getZ() - 2) + " 0 0");
			context.waitTicks(20);
			context.getInput().pressKey(options -> options.keyUse);
			context.waitForScreen(MachineScreen.class);
			context.getInput().setCursorPos(5, 200);
			context.waitTicks(10);
			SetupClientGameTest.shot(context, "plant_screen");
			context.setScreen(() -> null);
		}
	}
}

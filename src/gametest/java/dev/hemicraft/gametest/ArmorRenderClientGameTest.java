package dev.hemicraft.gametest;

import dev.hemicraft.tools.ToolsContent;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/**
 * Armour stands wearing the NanoSuit, the QuantumSuit and (seen from behind) the packs and the jetpack; screenshot
 * {@code armor} checks the equipment assets and worn textures (ADR-0021).
 */
public final class ArmorRenderClientGameTest implements FabricClientGameTest {
	@Override
	@SuppressWarnings("try")
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			context.waitFor(client -> client.level != null && client.player != null);
			singleplayer.getServer().runCommand("tp @a ~ ~ ~ 0 15");
			singleplayer.getServer().runCommand("time set noon");
			context.waitTicks(5);
			singleplayer.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				ServerLevel level = player.level();
				BlockPos origin = player.blockPosition().offset(-4, -1, 2);
				for (int x = 0; x < 9; x++) {
					for (int z = 0; z < 4; z++) {
						level.setBlockAndUpdate(origin.offset(x, 0, z), Blocks.SMOOTH_STONE.defaultBlockState());
						for (int y = 1; y <= 3; y++) {
							level.setBlockAndUpdate(origin.offset(x, y, z), Blocks.AIR.defaultBlockState());
						}
					}
				}
				stand(level, origin.offset(1, 1, 2), 180, List.of(ToolsContent.NANO_HELMET, ToolsContent.NANO_CHESTPLATE,
					ToolsContent.NANO_LEGGINGS, ToolsContent.NANO_BOOTS));
				stand(level, origin.offset(3, 1, 2), 180, List.of(ToolsContent.QUANTUM_HELMET, ToolsContent.QUANTUM_CHESTPLATE,
					ToolsContent.QUANTUM_LEGGINGS, ToolsContent.QUANTUM_BOOTS));
				stand(level, origin.offset(5, 1, 2), 0, List.of(ToolsContent.LAPPACK));
				stand(level, origin.offset(7, 1, 2), 0, List.of(ToolsContent.JETPACK));
			});
			context.waitTicks(30);
			SetupClientGameTest.shot(context, "armor");
		}
	}

	private static void stand(ServerLevel level, BlockPos pos, float yaw, List<Item> items) {
		ArmorStand stand = new ArmorStand(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
		stand.setYRot(yaw);
		stand.setYBodyRot(yaw);
		for (Item item : items) {
			ItemStack stack = new ItemStack(item);
			EquipmentSlot slot = stack.get(net.minecraft.core.component.DataComponents.EQUIPPABLE).slot();
			stand.setItemSlot(slot, stack);
		}
		level.addFreshEntity(stand);
	}
}

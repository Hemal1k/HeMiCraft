package dev.hemicraft.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hemicraft.backpack.BackpackContainer;
import dev.hemicraft.backpack.BackpackContent;
import dev.hemicraft.backpack.BackpackItem;
import dev.hemicraft.backpack.BackpackModule;
import dev.hemicraft.backpack.BackpackTier;
import dev.hemicraft.client.screen.BackpackScreen;
import dev.hemicraft.logistics.LogisticsContent;
import dev.hemicraft.logistics.storage.BulkCrateBlockEntity;
import dev.hemicraft.materials.Materials;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;


/** Opens worn backpacks with the backpack key; screenshots {@code backpack_*} show the screens and the pack on the back. */
public final class BackpackClientGameTest implements FabricClientGameTest {
	@Override
	@SuppressWarnings("try")
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			context.waitFor(client -> client.level != null && client.player != null);
			singleplayer.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				for (int i = 0; i < 3; i++) {
					BlockPos pos = player.blockPosition().offset(i - 1, 1, 3);
					player.level().setBlockAndUpdate(pos, LogisticsContent.BULK_CRATE.defaultBlockState());
					if (player.level().getBlockEntity(pos) instanceof BulkCrateBlockEntity crate && i < 2) {
						try (Transaction transaction = Transaction.openOuter()) {
							crate.storage.insert(ItemVariant.of(i == 0 ? Items.COBBLESTONE : Materials.TIN.ingot), 37 + 3000 * i, transaction);
							transaction.commit();
						}
					}
				}
				player.connection.teleport(player.blockPosition().getX() + 0.5, player.getY(), player.blockPosition().getZ() + 0.5, 0, 0);
			});
			context.waitTicks(10);
			SetupClientGameTest.shot(context, "bulk_crates");
			for (BackpackTier tier : BackpackTier.values()) {
				singleplayer.getServer().runOnServer(server -> {
					ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
					BackpackItem item = BackpackContent.BACKPACKS.get(tier);
					ItemStack stack = new ItemStack(item);
					item.setStoredEnergy(stack, item.capacity() / 2);
					player.setItemSlot(EquipmentSlot.CHEST, stack);
					stack = player.getItemBySlot(EquipmentSlot.CHEST);
					BackpackContainer contents = BackpackContainer.of(stack, player);
					contents.setItem(0, new ItemStack(BackpackContent.MODULES.get(BackpackModule.MAGNET)));
					contents.store(new ItemStack(Materials.TIN.raw, 40));
					contents.store(new ItemStack(Items.TORCH, 64));
					for (BackpackModule module : BackpackModule.values()) {
						contents.store(new ItemStack(BackpackContent.MODULES.get(module)));
					}
					for (BackpackTier other : BackpackTier.values()) {
						player.getInventory().setItem(other.ordinal(), new ItemStack(BackpackContent.BACKPACKS.get(other)));
					}
				});
				context.waitTicks(5);
				context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
				context.waitTicks(3);
				SetupClientGameTest.shot(context, "backpack_worn_" + tier.id);
				context.getInput().pressKey(InputConstants.KEY_B);
				context.waitFor(client -> client.gui.screen() instanceof BackpackScreen);
				context.waitTicks(3);
				SetupClientGameTest.shot(context, "backpack_" + tier.id);
				context.setScreen(() -> null);
				context.waitTicks(3);
			}
		}
	}
}

package dev.hemicraft.gametest;

import dev.hemicraft.logistics.terminal.TerminalContent;
import dev.hemicraft.logistics.terminal.TerminalMenu;
import dev.hemicraft.tools.MiningLaserItem;
import dev.hemicraft.tools.ToolsContent;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Mining laser and wireless terminal (2.1). */
public final class ToolsTwoGameTest {
	@GameTest
	public void laserBreaksALine(GameTestHelper helper) {
		for (int x = 1; x <= 7; x++) {
			helper.setBlock(new BlockPos(x, 2, 3), x == 5 ? Blocks.CHEST : Blocks.STONE);
		}
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Vec3 from = helper.absoluteVec(new Vec3(0.5, 2.5, 3.5));
		int broken = MiningLaserItem.fire(helper.getLevel(), player, from, new Vec3(1, 0, 0));
		helper.assertValueEqual(broken, 4, Component.literal("stops at the chest"));
		helper.assertBlockPresent(Blocks.CHEST, new BlockPos(5, 2, 3));
		helper.assertBlockPresent(Blocks.STONE, new BlockPos(6, 2, 3));
		helper.assertBlockPresent(Blocks.AIR, new BlockPos(4, 2, 3));
		helper.assertValueEqual(helper.getEntities(net.minecraft.world.entity.EntityTypes.ITEM).stream()
			.mapToInt(entity -> entity instanceof ItemEntity item && item.getItem().is(Items.COBBLESTONE) ? item.getItem().getCount() : 0).sum(), 4,
			Component.literal("cobblestone dropped"));
		helper.succeed();
	}

	@GameTest
	public void wirelessTerminalOpensWithinReach(GameTestHelper helper) {
		BlockPos terminal = new BlockPos(2, 2, 2);
		helper.setBlock(terminal, TerminalContent.TERMINAL);
		helper.setBlock(terminal.east(), Blocks.BARREL);
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ItemStack wireless = TerminalContent.WIRELESS_TERMINAL.charge(new ItemStack(TerminalContent.WIRELESS_TERMINAL));
		player.setItemInHand(InteractionHand.MAIN_HAND, wireless);
		wireless.getItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
		helper.assertFalse(player.containerMenu instanceof TerminalMenu, Component.literal("not linked yet"));
		wireless.useOn(new net.minecraft.world.item.context.UseOnContext(player, InteractionHand.MAIN_HAND,
			new net.minecraft.world.phys.BlockHitResult(helper.absoluteVec(Vec3.atCenterOf(terminal)), net.minecraft.core.Direction.UP, helper.absolutePos(terminal), false)));
		helper.assertTrue(wireless.has(TerminalContent.LINK), Component.literal("linked"));
		Vec3 near = helper.absoluteVec(new Vec3(2.5, 2, 4.5));
		player.teleportTo(near.x + 40, near.y, near.z);
		wireless.getItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
		helper.assertTrue(player.containerMenu instanceof TerminalMenu, Component.literal("opens 40 blocks away"));
		helper.assertTrue(player.containerMenu.stillValid(player), Component.literal("valid"));
		player.teleportTo(near.x + 80, near.y, near.z);
		helper.assertFalse(player.containerMenu.stillValid(player), Component.literal("80 blocks is too far"));
		helper.succeed();
	}
}

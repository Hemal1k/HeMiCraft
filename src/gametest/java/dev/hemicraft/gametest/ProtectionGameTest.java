package dev.hemicraft.gametest;

import dev.hemicraft.automation.ActuatorBlock;
import dev.hemicraft.automation.AutomationContent;
import dev.hemicraft.core.Protection;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Machines respect land that their owner may not change (ADR-0056). */
public final class ProtectionGameTest {
	private static final BlockPos MACHINE = new BlockPos(1, 2, 1);

	static {
		// stands in for a mod with claimed land: nobody may break lapis blocks
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, entity) -> !state.is(Blocks.LAPIS_BLOCK));
	}

	@GameTest(maxTicks = 60)
	public void breakerAsksForItsOwner(GameTestHelper helper) {
		for (int z = 0; z < 3; z++) { // owned and allowed, owned and refused, not owned
			BlockPos pos = MACHINE.offset(0, 0, z * 2);
			helper.setBlock(pos, AutomationContent.BLOCK_BREAKER.defaultBlockState().setValue(ActuatorBlock.FACING, Direction.EAST));
			helper.setBlock(pos.east(), z == 0 ? Blocks.STONE : Blocks.LAPIS_BLOCK);
			if (z < 2) {
				Protection.placed(helper.getLevel(), helper.absolutePos(pos), helper.makeMockPlayer(GameType.SURVIVAL));
			}
			helper.setBlock(pos.above(), Blocks.REDSTONE_BLOCK);
		}
		helper.runAfterDelay(20, () -> {
			helper.assertBlockPresent(Blocks.AIR, MACHINE.east());
			helper.assertBlockPresent(Blocks.LAPIS_BLOCK, MACHINE.east().south(2));
			helper.assertBlockPresent(Blocks.AIR, MACHINE.east().south(4));
			helper.succeed();
		});
	}

	@GameTest
	public void ownerIsSaved(GameTestHelper helper) {
		helper.setBlock(MACHINE, AutomationContent.BLOCK_BREAKER);
		helper.setBlock(MACHINE.east(), Blocks.LAPIS_BLOCK);
		BlockPos pos = helper.absolutePos(MACHINE);
		Protection.placed(helper.getLevel(), pos, helper.makeMockPlayer(GameType.SURVIVAL));
		BlockEntity entity = helper.getLevel().getBlockEntity(pos);
		BlockEntity loaded = BlockEntity.loadStatic(pos, entity.getBlockState(), entity.saveWithFullMetadata(helper.getLevel().registryAccess()),
			helper.getLevel().registryAccess());
		helper.assertFalse(Protection.mayChange(helper.getLevel(), loaded, pos.east()), Component.literal("owner lost"));
		helper.succeed();
	}
}

package dev.hemicraft.gametest;

import dev.hemicraft.energy.EnergyContent;
import dev.hemicraft.energy.storage.StorageBlockEntity;
import dev.hemicraft.energy.storage.StorageTier;
import dev.hemicraft.teleport.FrequencyTransmitterItem;
import dev.hemicraft.teleport.TeleportContent;
import dev.hemicraft.teleport.TeleporterBlockEntity;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Phase 9 teleporter (ADR-0025). */
public final class TeleportGameTest {
	private static final BlockPos FROM = new BlockPos(1, 1, 1);
	private static final BlockPos TO = new BlockPos(5, 1, 1);

	private static void use(GameTestHelper helper, Player player, ItemStack stack, BlockPos relative) {
		BlockPos abs = helper.absolutePos(relative);
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
			new BlockHitResult(Vec3.atCenterOf(abs).relative(Direction.UP, 0.5), Direction.UP, abs, false)));
	}

	private static TeleporterBlockEntity linkedPair(GameTestHelper helper) {
		helper.setBlock(FROM, TeleportContent.TELEPORTER);
		helper.setBlock(TO, TeleportContent.TELEPORTER);
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		ItemStack transmitter = new ItemStack(TeleportContent.FREQUENCY_TRANSMITTER);
		use(helper, player, transmitter, FROM);
		helper.assertTrue(FrequencyTransmitterItem.stored(transmitter).isPresent(), "first teleporter stored");
		use(helper, player, transmitter, TO);
		helper.assertTrue(FrequencyTransmitterItem.stored(transmitter).isEmpty(), "transmitter cleared after linking");
		TeleporterBlockEntity from = helper.getBlockEntity(FROM, TeleporterBlockEntity.class);
		helper.assertValueEqual(from.target(), helper.absolutePos(TO), "source target");
		helper.assertValueEqual(helper.getBlockEntity(TO, TeleporterBlockEntity.class).target(), helper.absolutePos(FROM),
			"link is both ways");
		return from;
	}

	@GameTest
	public void transmitterLinksAndPigTravels(GameTestHelper helper) {
		TeleporterBlockEntity from = linkedPair(helper);
		helper.setBlock(FROM.north(), EnergyContent.STORAGE.get(StorageTier.MFE).block());
		StorageBlockEntity storage = helper.getBlockEntity(FROM.north(), StorageBlockEntity.class);
		storage.energy().setStored(100_000);
		Pig pig = helper.spawn(EntityTypes.PIG, FROM.above());
		helper.assertValueEqual(from.teleport(helper.getLevel()), 1, "entities sent");
		helper.assertTrue(pig.blockPosition().equals(helper.absolutePos(TO.above())), "pig on the target pad");
		long cost = TeleporterBlockEntity.cost(100, 4.0);
		helper.assertValueEqual(cost, 3_171L, "IC2 cost for an animal over 4 blocks");
		helper.assertValueEqual(storage.energy().stored(), 100_000 - cost, "energy taken from the storage");
		helper.succeed();
	}

	@GameTest
	public void noStorageNoTeleport(GameTestHelper helper) {
		TeleporterBlockEntity from = linkedPair(helper);
		Pig pig = helper.spawn(EntityTypes.PIG, FROM.above());
		helper.assertValueEqual(from.teleport(helper.getLevel()), 0, "entities sent without energy");
		helper.assertTrue(pig.blockPosition().equals(helper.absolutePos(FROM.above())), "pig stays");
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void redstoneTriggersTeleport(GameTestHelper helper) {
		linkedPair(helper);
		helper.setBlock(FROM.north(), EnergyContent.STORAGE.get(StorageTier.MFE).block());
		helper.getBlockEntity(FROM.north(), StorageBlockEntity.class).energy().setStored(100_000);
		Pig pig = helper.spawn(EntityTypes.PIG, FROM.above());
		helper.setBlock(FROM.south(), Blocks.REDSTONE_BLOCK);
		helper.succeedWhen(() -> helper.assertTrue(pig.blockPosition().equals(helper.absolutePos(TO.above())),
			"pig moved by the powered teleporter"));
	}
}

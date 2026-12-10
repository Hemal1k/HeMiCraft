package dev.hemicraft.gametest;

import dev.hemicraft.automation.AutomationContent;
import dev.hemicraft.logistics.LogisticsContent;
import dev.hemicraft.logistics.pipe.AbstractPipeBlock;
import dev.hemicraft.logistics.pipe.PipeGate;
import dev.hemicraft.logistics.pipe.PipeType;
import dev.hemicraft.machine.DirectionalMachineBlock;
import dev.hemicraft.redstone.RedstoneContent;
import dev.hemicraft.redstone.gate.GateKind;
import dev.hemicraft.redstone.part.PartHostBlockEntity;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;

/**
 * Lays out wires on a stone pad in front of the player and takes a screenshot (build/run/clientGameTest/screenshots):
 * checks the part host model (powered and unpowered red alloy, insulated colours, bundled cables, corners, walls).
 */
public final class RedstoneRenderClientGameTest implements FabricClientGameTest {
	private static final int FLOOR = Direction.DOWN.ordinal();

	@Override
	@SuppressWarnings("try")
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			context.waitFor(client -> client.level != null && client.player != null);
			singleplayer.getServer().runCommand("tp @a ~ ~ ~ 0 35");
			singleplayer.getServer().runCommand("time set noon");
			context.waitTicks(5);
			singleplayer.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				ServerLevel level = player.level();
				BlockPos origin = player.blockPosition().offset(-4, -1, 1);
				for (int x = 0; x < 9; x++) {
					for (int z = 0; z < 6; z++) {
						level.setBlockAndUpdate(origin.offset(x, 0, z), Blocks.SMOOTH_STONE.defaultBlockState());
						for (int y = 1; y <= 3; y++) {
							level.setBlockAndUpdate(origin.offset(x, y, z), Blocks.AIR.defaultBlockState());
						}
					}
				}
				BlockPos row = origin.above();
				// powered red alloy line with a branch, and an unpowered one
				level.setBlockAndUpdate(row, Blocks.REDSTONE_BLOCK.defaultBlockState());
				for (int x = 1; x <= 6; x++) {
					PartHostBlockEntity.place(level, row.east(x), FLOOR, RedstoneContent.RED_ALLOY_WIRE.create());
				}
				PartHostBlockEntity.place(level, row.east(3).south(), FLOOR, RedstoneContent.RED_ALLOY_WIRE.create());
				level.setBlockAndUpdate(row.east(7), Blocks.REDSTONE_LAMP.defaultBlockState());
				// insulated wires of every colour, one per space
				BlockPos colours = row.south(2);
				for (int i = 0; i < 8; i++) {
					PartHostBlockEntity.place(level, colours.east(i), FLOOR, RedstoneContent.INSULATED_WIRES.get(DyeColor.byId(i)).create());
					PartHostBlockEntity.place(level, colours.east(i).south(), FLOOR,
						RedstoneContent.INSULATED_WIRES.get(DyeColor.byId(i + 8)).create());
				}
				// bundled cables and a wire going up a block and onto its wall
				BlockPos bundled = row.south(4);
				PartHostBlockEntity.place(level, bundled, FLOOR, RedstoneContent.BUNDLED_CABLE.create());
				PartHostBlockEntity.place(level, bundled.east(), FLOOR, RedstoneContent.BUNDLED_CABLES.get(DyeColor.RED).create());
				PartHostBlockEntity.place(level, bundled.east(2), FLOOR, RedstoneContent.BUNDLED_CABLES.get(DyeColor.BLUE).create());
				level.setBlockAndUpdate(bundled.east(5), Blocks.STONE.defaultBlockState());
				PartHostBlockEntity.place(level, bundled.east(4), FLOOR, RedstoneContent.RED_ALLOY_WIRE.create());
				PartHostBlockEntity.place(level, bundled.east(4), Direction.EAST.ordinal(), RedstoneContent.RED_ALLOY_WIRE.create());
				PartHostBlockEntity.place(level, bundled.east(4).above(), Direction.EAST.ordinal(), RedstoneContent.RED_ALLOY_WIRE.create());
				PartHostBlockEntity.place(level, bundled.east(5).above(), FLOOR, RedstoneContent.RED_ALLOY_WIRE.create());
			});
			context.waitTicks(20);
			SetupClientGameTest.shot(context, "redstone");
			singleplayer.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				ServerLevel level = player.level();
				BlockPos origin = player.blockPosition().offset(-4, 0, 1);
				for (int x = 0; x < 9; x++) {
					for (int z = 0; z < 6; z++) {
						for (int y = 0; y <= 2; y++) {
							level.setBlockAndUpdate(origin.offset(x, y, z), Blocks.AIR.defaultBlockState());
						}
					}
				}
				// all gates, three rows of eight, then lit and dark lamps
				GateKind[] kinds = GateKind.values();
				for (int i = 0; i < kinds.length; i++) {
					PartHostBlockEntity.place(level, origin.offset(i % 8, 0, i / 8), FLOOR, RedstoneContent.GATES.get(kinds[i]).create());
				}
				for (int i = 0; i < 8; i++) {
					DyeColor color = DyeColor.byId(i * 2);
					level.setBlockAndUpdate(origin.offset(i, 0, 4), (i % 2 == 0 ? RedstoneContent.LAMPS : RedstoneContent.INVERTED_LAMPS)
						.get(color).defaultBlockState());
				}
				level.setBlockAndUpdate(origin.offset(8, 0, 4), Blocks.REDSTONE_BLOCK.defaultBlockState());
			});
			context.waitTicks(30);
			SetupClientGameTest.shot(context, "gates");
			singleplayer.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				ServerLevel level = player.level();
				BlockPos origin = player.blockPosition().offset(-4, -1, 3);
				for (int x = -1; x < 10; x++) {
					for (int z = -3; z < 7; z++) {
						for (int y = 0; y <= 3; y++) {
							level.setBlockAndUpdate(origin.offset(x, y, z), Blocks.AIR.defaultBlockState());
						}
					}
				}
				// a frame motor with a frame platform carrying a chest and stone, and a gated pipe line
				level.setBlockAndUpdate(origin.offset(0, 0, 1), AutomationContent.FRAME_MOTOR.block().defaultBlockState()
					.setValue(DirectionalMachineBlock.FACING, Direction.EAST));
				for (int x = 1; x <= 3; x++) {
					for (int z = 0; z <= 2; z++) {
						level.setBlockAndUpdate(origin.offset(x, 0, z), AutomationContent.MOTION_FRAME.defaultBlockState());
					}
				}
				level.setBlockAndUpdate(origin.offset(2, 1, 1), Blocks.CHEST.defaultBlockState());
				level.setBlockAndUpdate(origin.offset(3, 1, 2), Blocks.STONE.defaultBlockState());
				BlockPos pipes = origin.offset(0, 0, 4);
				for (int x = 0; x < 7; x++) {
					level.setBlockAndUpdate(pipes.east(x), LogisticsContent.ITEM_PIPES.get(PipeType.STONE).defaultBlockState());
				}
				level.setBlockAndUpdate(pipes.east(2), level.getBlockState(pipes.east(2)).setValue(AbstractPipeBlock.GATE, PipeGate.SENSOR));
				level.setBlockAndUpdate(pipes.east(4), level.getBlockState(pipes.east(4)).setValue(AbstractPipeBlock.GATE, PipeGate.VALVE));
			});
			singleplayer.getServer().runCommand("kill @e[type=item]");
			context.waitTicks(30);
			SetupClientGameTest.shot(context, "frames");
		}
	}
}

package dev.hemicraft.gametest;

import dev.hemicraft.redstone.RedstoneContent;
import dev.hemicraft.redstone.lamp.LightFixtureBlock;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Light fixtures and cage lamps (ADR-0033) on a wall, on the floor and under a ledge, lit (inverted) and dark, in the
 * evening: checks models and rotations on a client (screenshot {@code lights}).
 */
public final class LightsRenderClientGameTest implements FabricClientGameTest {
	@Override
	@SuppressWarnings("try")
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			context.waitFor(client -> client.level != null && client.player != null);
			singleplayer.getServer().runCommand("time set 13000");
			context.waitTicks(5);
			BlockPos origin = singleplayer.getServer().computeOnServer(server -> {
				ServerLevel level = server.overworld();
				BlockPos feet = server.getPlayerList().getPlayers().getFirst().blockPosition();
				BlockPos start = feet.offset(-4, -1, 4);
				for (int x = 0; x < 9; x++) {
					for (int z = -1; z <= 1; z++) {
						level.setBlockAndUpdate(start.offset(x, 0, z), Blocks.STONE.defaultBlockState());
						for (int y = 1; y <= 4; y++) {
							level.setBlockAndUpdate(start.offset(x, y, z), z == 1 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState());
						}
					}
					level.setBlockAndUpdate(start.offset(x, 4, 0), Blocks.STONE.defaultBlockState()); // ledge over the floor row
				}
				for (int i = 0; i < 8; i++) {
					DyeColor color = DyeColor.byId(i * 2 + 1);
					LightFixtureBlock.Kind kind = i % 2 == 0 ? LightFixtureBlock.Kind.FIXTURE : LightFixtureBlock.Kind.CAGE;
					boolean lit = i < 4;
					place(level, start.offset(i, 2, 0), kind, color, lit, Direction.NORTH); // on the wall
					place(level, start.offset(i, 1, 0), kind == LightFixtureBlock.Kind.CAGE ? LightFixtureBlock.Kind.FIXTURE : LightFixtureBlock.Kind.CAGE,
						color, !lit, Direction.UP); // on the floor
					place(level, start.offset(i, 3, 0), kind, color, !lit, Direction.DOWN); // under the ledge
				}
				return start;
			});
			singleplayer.getServer().runCommand("tp @a " + (origin.getX() + 4.5) + " " + (origin.getY() + 1) + " " + (origin.getZ() - 4.5)
				+ " 0 10");
			context.waitTicks(20);
			SetupClientGameTest.shot(context, "lights");
			// segment displays with different digits and a project bench in place of the floor row (ADR-0034)
			singleplayer.getServer().runOnServer(server -> {
				ServerLevel level = server.overworld();
				for (int i = 0; i < 8; i++) {
					level.setBlock(origin.offset(i, 1, 0), RedstoneContent.SEGMENT_DISPLAY.defaultBlockState()
						.setValue(dev.hemicraft.redstone.lamp.SegmentDisplayBlock.FACING, Direction.NORTH)
						.setValue(dev.hemicraft.redstone.lamp.SegmentDisplayBlock.VALUE, i * 2 + 1), 2);
				}
				level.setBlock(origin.offset(8, 1, 0), RedstoneContent.PROJECT_BENCH.defaultBlockState(), 2);
			});
			context.waitTicks(20);
			SetupClientGameTest.shot(context, "displays");
		}
	}

	private static void place(ServerLevel level, BlockPos pos, LightFixtureBlock.Kind kind, DyeColor color, boolean lit, Direction facing) {
		BlockState state = (lit ? RedstoneContent.INVERTED_FIXTURES : RedstoneContent.FIXTURES).get(kind).get(color).defaultBlockState()
			.setValue(LightFixtureBlock.FACING, facing);
		level.setBlockAndUpdate(pos, state);
	}
}

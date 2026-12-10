package dev.hemicraft.gametest;

import dev.hemicraft.client.ClientConfig;
import dev.hemicraft.village.Engineer;
import dev.hemicraft.worldgen.MineHeadPiece;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.StructureTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;

/** Vanilla structures with an industrial touch (ADR-0042): the headframe of a mineshaft and the workshop of a village. */
public final class VillageClientGameTest implements FabricClientGameTest {
	@Override
	@SuppressWarnings("try")
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(creator -> {
			creator.setSeed("unified");
			creator.setAllowCommands(true);
		}).create()) {
			context.waitFor(client -> client.level != null && client.player != null);
			ClientConfig.get().map.minimap = false;
			game.getServer().runCommand("time set noon");
			game.getServer().runCommand("weather clear");
			game.getServer().runCommand("gamemode spectator @a");
			game.getServer().runCommand("gamerule send_command_feedback false");
			game.getServer().runCommand("effect give @a night_vision 600 0 true");
			BlockPos mine = game.getServer().computeOnServer(server -> mine(server.overworld()));
			System.out.println("headframe box at " + mine);
			view(context, game, mine.offset(-15, 14, -15), mine.above(4), 400);
			SetupClientGameTest.shot(context, "mine_head");
			view(context, game, mine.offset(0, 1, 1), mine.below(30), 40);
			SetupClientGameTest.shot(context, "mine_shaft");
			System.out.println("shaft box " + game.getServer().computeOnServer(server -> shaft(server.overworld(), mine)));
			view(context, game, mine.offset(0, -30, 1), mine.below(60), 60);
			SetupClientGameTest.shot(context, "mine_shaft_deep");
			BlockPos village = game.getServer().computeOnServer(server -> village(server.overworld()));
			System.out.println("workshop box at " + village);
			view(context, game, village.offset(-9, 5, -9), village, 300);
			SetupClientGameTest.shot(context, "village_workshop");
			view(context, game, village.offset(9, 5, 9), village, 60);
			SetupClientGameTest.shot(context, "village_workshop_back");
			view(context, game, village.offset(0, -2, 0), village.offset(3, -2, 1), 60);
			SetupClientGameTest.shot(context, "village_workshop_inside");
			game.getServer().runCommand("summon villager " + village.getX() + " " + (village.getY() + 12) + " " + village.getZ()
				+ " {NoAI:1b,VillagerData:{profession:\"hemicraft:engineer\",level:2,type:\"minecraft:plains\"}}");
			view(context, game, village.offset(0, 12, 3), village.above(13), 40);
			SetupClientGameTest.shot(context, "village_engineer");
		}
	}

	private static void view(ClientGameTestContext context, TestSingleplayerContext game, BlockPos from, BlockPos target, int ticks) {
		game.getServer().runCommand("tp @a " + from.getX() + " " + from.getY() + " " + from.getZ() + " facing " + target.getX() + " " + target.getY()
			+ " " + target.getZ());
		context.waitTicks(ticks);
	}

	/** The first solid block below the headframe in every column of the shaft. */
	private static String shaft(ServerLevel level, BlockPos mine) {
		StringBuilder text = new StringBuilder();
		for (int x = -2; x <= 2; x++) {
			for (int z = -2; z <= 2; z++) {
				BlockPos.MutableBlockPos pos = mine.offset(x, 0, z).mutable();
				while (level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && pos.getY() > level.getMinY()) {
					pos.move(0, -1, 0);
				}
				text.append(pos.getY()).append(' ').append(level.getBlockState(pos).getBlock().getName().getString()).append(", ");
			}
		}
		return text.toString();
	}

	private static BlockPos mine(ServerLevel level) {
		Structure mineshaft = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(BuiltinStructures.MINESHAFT).value();
		for (int x = -60; x <= 60; x++) {
			for (int z = -60; z <= 60; z++) {
				var start = level.getChunk(x, z, ChunkStatus.STRUCTURE_STARTS).getStartForStructure(mineshaft);
				if (start != null) {
					for (var piece : start.getPieces()) {
						if (piece instanceof MineHeadPiece) {
							return piece.getBoundingBox().getCenter().atY(piece.getBoundingBox().maxY() - 14);
						}
					}
				}
			}
		}
		throw new AssertionError("no mineshaft with a headframe");
	}

	private static BlockPos village(ServerLevel level) {
		TagKey<Structure> villages = StructureTags.VILLAGE;
		for (int angle = 0; angle < 24; angle++) {
			BlockPos from = BlockPos.containing(Math.cos(angle) * angle * 120, 64, Math.sin(angle) * angle * 120);
			BlockPos found = level.findNearestMapStructure(villages, from, 40, false);
			if (found == null) {
				continue;
			}
			ChunkPos chunk = ChunkPos.containing(found);
			for (var start : level.getChunk(chunk.x(), chunk.z(), ChunkStatus.STRUCTURE_STARTS).getAllStarts().values()) {
				for (var piece : start.getPieces()) {
					if (piece.toString().contains("_workshop") || piece instanceof net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece p
							&& p.getElement().toString().contains("_workshop")) {
						return piece.getBoundingBox().getCenter();
					}
				}
			}
		}
		throw new AssertionError("no village with a workshop of " + Engineer.VILLAGES);
	}
}

package dev.hemicraft.gametest;

import dev.hemicraft.client.ClientConfig;
import dev.hemicraft.worldgen.RuinKind;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructurePiece;

/** Every kind of ruin (ADR-0042) generates in a normal world and its chest has loot; pictures from outside and inside. */
public final class RuinsClientGameTest implements FabricClientGameTest {
	private record Found(BoundingBox box, BlockPos chest, List<Map.Entry<String, BoundingBox>> pieces) {
	}

	@Override
	@SuppressWarnings("try")
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext singleplayer = context.worldBuilder().setUseConsistentSettings(false)
				.adjustSettings(creator -> {
					creator.setSeed("unified");
					creator.setAllowCommands(true);
				}).create()) {
			context.waitFor(client -> client.level != null && client.player != null);
			singleplayer.getServer().runCommand("time set noon");
			singleplayer.getServer().runCommand("weather clear");
			singleplayer.getServer().runCommand("gamemode spectator @a");
			singleplayer.getServer().runCommand("effect give @a night_vision 600 0 true");
			ClientConfig.get().map.minimap = false;
			singleplayer.getServer().runCommand("gamerule send_command_feedback false");
			context.waitTicks(5);
			for (RuinKind kind : RuinKind.values()) {
				Found found = singleplayer.getServer().computeOnServer(server -> find(server.overworld(), kind));
				BoundingBox box = found.box();
				System.out.println(kind + " box " + box + ", " + (int) Math.sqrt(box.getCenter().distSqr(BlockPos.ZERO)) + " blocks from the origin");
				int span = Math.max(box.getXSpan(), box.getZSpan());
				BlockPos center = box.getCenter();
				int top = singleplayer.getServer().computeOnServer(server ->
					server.overworld().getHeight(Heightmap.Types.WORLD_SURFACE, center.getX() - span / 2, center.getZ() - span / 2));
				int ground = singleplayer.getServer().computeOnServer(server ->
					server.overworld().getHeight(Heightmap.Types.OCEAN_FLOOR, center.getX(), center.getZ()));
				view(context, singleplayer, center.getX() - span / 2 - 6, Math.max(top + 6, ground + 10 + span / 4), center.getZ() - span / 2 - 6,
					center.atY(ground), 300);
				SetupClientGameTest.shot(context, "ruin_" + kind.id);
				BlockPos chest = found.chest();
				view(context, singleplayer, chest.getX() + 3, chest.getY() + 1, chest.getZ() - 3, chest, 40);
				SetupClientGameTest.shot(context, "ruin_" + kind.id + "_chest");
				Set<String> seen = new HashSet<>();
				for (var piece : found.pieces()) {
					String name = piece.getKey();
					if (seen.add(name)) {
						BoundingBox b = piece.getValue();
						boolean lab = name.contains("lab/");
						if (lab) {
							view(context, singleplayer, b.minX() + 1, b.minY() + (b.getYSpan() > 6 ? 4 : 2), b.minZ() + 1, b.getCenter(), 30);
						} else {
							view(context, singleplayer, b.minX() - 9, b.minY() + 9 + b.getYSpan() / 2, b.minZ() - 9, b.getCenter(), 60);
						}
						SetupClientGameTest.shot(context, "piece_" + name.replace('/', '_'));
					}
				}
			}
		}
	}

	private static void view(ClientGameTestContext context, TestSingleplayerContext game, int x, int y, int z, BlockPos target, int ticks) {
		game.getServer().runCommand("tp @a " + x + " " + y + " " + z + " facing " + target.getX() + " " + target.getY() + " " + target.getZ());
		context.waitTicks(ticks);
	}

	private static final Pattern NAME = Pattern.compile("ruins/([a-z_/]+)_[0-9]");

	private static Found find(ServerLevel level, RuinKind kind) {
		var structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(kind.structure());
		var nearest = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(structure), BlockPos.ZERO, 30, false);
		if (nearest == null) {
			throw new AssertionError("no " + kind + " within 30 regions");
		}
		BlockPos pos = nearest.getFirst();
		var start = level.getChunk(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()), ChunkStatus.STRUCTURE_STARTS)
			.getStartForStructure(structure.value());
		BoundingBox box = start.getBoundingBox();
		List<Map.Entry<String, BoundingBox>> pieces = new ArrayList<>();
		for (StructurePiece piece : start.getPieces()) {
			Matcher name = NAME.matcher(((PoolElementStructurePiece) piece).getElement().toString());
			if (name.find()) {
				pieces.add(Map.entry(name.group(1), piece.getBoundingBox()));
			}
		}
		System.out.println(kind + " pieces " + pieces.stream().collect(Collectors.groupingBy(Map.Entry::getKey, TreeMap::new, Collectors.counting())));
		for (BlockPos at : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
			if (level.getBlockEntity(at) instanceof ChestBlockEntity chest) {
				chest.unpackLootTable(null);
				if (chest.isEmpty()) {
					throw new AssertionError(kind + " has an empty chest");
				}
				return new Found(box, at.immutable(), pieces.size() > 1 ? pieces : List.of());
			}
		}
		throw new AssertionError(kind + " has no chest");
	}
}

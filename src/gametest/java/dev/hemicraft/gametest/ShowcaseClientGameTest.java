package dev.hemicraft.gametest;

import dev.hemicraft.logistics.fluid.TankBlockEntity;
import dev.hemicraft.logistics.pipe.AbstractPipeBlock;
import dev.hemicraft.logistics.pipe.FluidPipeBlockEntity;
import dev.hemicraft.logistics.pipe.PipeBlockEntity;
import dev.hemicraft.logistics.pipe.PipeType;
import dev.hemicraft.logistics.pipe.TravellingItem;
import dev.hemicraft.redstone.part.PartHostBlockEntity;
import dev.hemicraft.redstone.part.PartItem;
import dev.hemicraft.worldgen.HCFeatures;
import dev.hemicraft.worldgen.VolcanoKind;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.minecraft.client.CloudStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/**
 * Builds and photographs the scenes of the wiki. Not part of the normal test run: the environment variable
 * {@value #VARIABLE} names the file with the scenes (docs: wiki/scenes.txt), which also explains its commands.
 */
public final class ShowcaseClientGameTest implements FabricClientGameTest {
	private static final String VARIABLE = "HC_SHOWCASE";
	private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

	@Override
	@SuppressWarnings("try")
	public void runTest(ClientGameTestContext context) {
		String file = System.getenv(VARIABLE);
		if (file == null) {
			return;
		}
		List<String> lines;
		try {
			lines = Files.readAllLines(Path.of(file));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		context.runOnClient(client -> client.options.renderDistance().set(16));
		try (TestSingleplayerContext singleplayer = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(creator -> {
			creator.setSeed("unified");
			creator.setAllowCommands(true);
		}).create()) {
			context.waitFor(client -> client.level != null && client.player != null);
			BlockPos site = singleplayer.getServer().computeOnServer(server -> site(server.overworld()));
			for (String command : List.of("gamerule advance_time false", "gamerule advance_weather false", "gamerule spawn_mobs false", "time set 4000",
					"gamerule send_command_feedback false", "gamemode spectator @a", "tp @a " + site.getX() + " " + (site.getY() + 20) + " " + site.getZ())) {
				singleplayer.getServer().runCommand(command);
			}
			context.waitTicks(300);
			for (String line : lines) {
				if (line.isBlank() || line.startsWith("#")) {
					continue;
				}
				String[] args = line.split(" ");
				switch (args[0]) {
					case "!wait" -> context.waitTicks(Integer.parseInt(args[1]));
					case "!shot" -> {
						singleplayer.getServer().runCommand("tp @a " + (site.getX() + Double.parseDouble(args[2])) + " "
							+ (site.getY() + Double.parseDouble(args[3]) - 1.62) + " " + (site.getZ() + Double.parseDouble(args[4])) + " " + args[5] + " " + args[6]);
						context.waitTicks(60);
						SetupClientGameTest.shot(context, args[1], args.length > 8 ? Integer.parseInt(args[7]) : 2560, args.length > 8 ? Integer.parseInt(args[8]) : 1440);
					}
					case "!panorama" -> { // six pictures around a place, for the main menu
						context.runOnClient(client -> client.options.cloudStatus().set(CloudStatus.FANCY));
						for (int turn = 1; turn <= 4; turn++) { // only what has been in view is drawn
							singleplayer.getServer().runCommand("tp @a " + (site.getX() + Double.parseDouble(args[1])) + " "
								+ (site.getY() + Double.parseDouble(args[2]) - 1.62) + " " + (site.getZ() + Double.parseDouble(args[3])) + " " + turn * 90 + " 10");
							context.waitTicks(100);
						}
						singleplayer.getServer().runCommand("execute as @a at @s run tp @s ~ ~ ~ " + args[4] + " 0");
						context.waitTicks(20);
						context.runOnClient(client -> client.grabPanoramixScreenshot(client.gameDirectory));
						context.waitTicks(100);
					}
					default -> {
						if (line.startsWith("!")) {
							singleplayer.getServer().runOnServer(server -> direct(server.overworld(), site, args));
						} else {
							singleplayer.getServer().runCommand("execute positioned " + site.getX() + " " + site.getY() + " " + site.getZ() + " run " + line);
						}
					}
				}
			}
		}
	}

	/** In front of the nearest stratovolcano. */
	private static BlockPos site(ServerLevel level) {
		var volcano = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(HCFeatures.volcano(VolcanoKind.STRATOVOLCANO));
		BlockPos at = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(volcano), BlockPos.ZERO, 30, false)
			.getFirst().offset(8, 0, -160);
		level.getChunk(at);
		int height = 0;
		for (int x = -30; x <= 30; x += 15) {
			for (int z = -10; z <= 35; z += 15) {
				level.getChunk(at.offset(x, 0, z));
				height += ground(level, at.getX() + x, at.getZ() + z);
			}
		}
		return at.atY(Math.max(height / 20 + 1, 65));
	}

	private static int ground(ServerLevel level, int x, int z) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z), z);
		while (pos.getY() > 50) {
			BlockState state = level.getBlockState(pos);
			if (state.is(BlockTags.DIRT) || state.is(Blocks.GRASS_BLOCK) || state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(Blocks.GRAVEL) || state.is(Blocks.SAND)) {
				return pos.getY();
			}
			pos.move(Direction.DOWN);
		}
		return pos.getY();
	}

	private static void direct(ServerLevel level, BlockPos site, String[] args) {
		switch (args[0]) {
			case "!flat" -> flatten(level, site, number(args, 1), number(args, 2), number(args, 3), number(args, 4));
			case "!settle" -> {
				for (BlockPos pos : BlockPos.betweenClosed(site.offset(number(args, 1), -3, number(args, 2)), site.offset(number(args, 3), 24, number(args, 4)))) {
					BlockState state = level.getBlockState(pos);
					if (state.getBlock() instanceof AbstractPipeBlock) {
						AbstractPipeBlock.refreshConnections(level, pos);
					} else if (!state.isAir()) {
						BlockState updated = Block.updateFromNeighbourShapes(state, level, pos);
						if (updated != state && !updated.isAir()) {
							level.setBlock(pos, updated, QUIET);
						}
					}
				}
			}
			case "!part" -> {
				PartItem item = (PartItem) BuiltInRegistries.ITEM.getValue(Identifier.parse("hemicraft:" + args[1]));
				BlockPos pos = at(site, args, 2);
				if (!PartHostBlockEntity.place(level, pos, Direction.byName(args[5]).ordinal(), item.partType().create())) {
					throw new AssertionError("no room for " + String.join(" ", args));
				}
			}
			case "!fluid" -> {
				var tank = switch (level.getBlockEntity(at(site, args, 3))) {
					case TankBlockEntity entity -> entity.tank;
					case FluidPipeBlockEntity entity -> entity.tank();
					case null, default -> throw new AssertionError("no tank: " + String.join(" ", args));
				};
				tank.variant = FluidVariant.of(BuiltInRegistries.FLUID.getValue(Identifier.parse(args[1])));
				tank.amount = Math.min(tank.getCapacity(), (long) (Double.parseDouble(args[2]) * FluidConstants.BUCKET));
			}
			case "!send" -> {
				if (level.getBlockEntity(at(site, args, 2)) instanceof PipeBlockEntity pipe) {
					ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(args[1])));
					pipe.receive(level, new TravellingItem(stack, Direction.byName(args[5]), null, 0.3F, PipeType.EXTRACT_SPEED));
				}
			}
			default -> throw new AssertionError("unknown: " + args[0]);
		}
	}

	private static int number(String[] args, int index) {
		return Integer.parseInt(args[index]);
	}

	private static BlockPos at(BlockPos site, String[] args, int index) {
		return site.offset(number(args, index), number(args, index + 1), number(args, index + 2));
	}

	/** Levels the ground; around the edge the land slopes back to where it was. */
	private static void flatten(ServerLevel level, BlockPos site, int x0, int z0, int x1, int z1) {
		int margin = 40;
		for (int x = x0 - margin; x <= x1 + margin; x++) {
			for (int z = z0 - margin; z <= z1 + margin; z++) {
				double away = Math.hypot(Math.max(0, Math.max(x0 - x, x - x1)), Math.max(0, Math.max(z0 - z, z - z1)));
				int old = ground(level, site.getX() + x, site.getZ() + z) - site.getY() + 1;
				// uneven edges look less like a digger was here
				double uneven = 3 * Math.sin(x * 0.21 + 2 * Math.sin(z * 0.13)) + 2 * Math.sin(z * 0.27 + x * 0.09);
				int slope = away == 0 ? 0 : (int) Math.max(0, (away + uneven - 3) * 0.55);
				int height = Math.clamp(old, -slope, slope);
				BlockPos column = site.offset(x, 0, z);
				if (away > 0 && height == old) {
					continue;
				}
				for (int y = 60; y >= height; y--) {
					if (!level.isEmptyBlock(column.above(y))) {
						level.setBlock(column.above(y), Blocks.AIR.defaultBlockState(), QUIET);
					}
				}
				for (int y = height - 1; y >= Math.min(old, height) - 4; y--) {
					level.setBlock(column.above(y), (y == height - 1 ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState(), QUIET);
				}
			}
		}
		// leaves whose tree is gone
		for (BlockPos pos : BlockPos.betweenClosed(site.offset(x0 - margin, 0, z0 - margin), site.offset(x1 + margin, 60, z1 + margin))) {
			if (level.getBlockState(pos).is(BlockTags.LEAVES)
				&& level.getBlockStates(AABB.encapsulatingFullBlocks(pos.offset(-3, -3, -3), pos.offset(3, 2, 3))).noneMatch(state -> state.is(BlockTags.LOGS))) {
				level.setBlock(pos, Blocks.AIR.defaultBlockState(), QUIET);
			}
		}
	}
}

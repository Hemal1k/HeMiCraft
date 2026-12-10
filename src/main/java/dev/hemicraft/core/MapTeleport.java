package dev.hemicraft.core;

import dev.hemicraft.HeMiCraft;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Teleport from the world map. The client only knows the map, so the server picks the spot: on the surface the top of
 * the ground, underground (cave map, the Nether) the nearest place with a floor and room to stand. The teleport itself
 * is the /tp command, so it needs the same permission.
 */
public final class MapTeleport {
	/** How far up and down to look for room underground. */
	private static final int SEARCH = 64;

	private MapTeleport() {
	}

	public record Payload(int x, int y, int z, boolean underground) implements CustomPacketPayload {
		public static final Type<Payload> TYPE = new Type<>(HeMiCraft.id("map_teleport"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Payload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Payload::x,
			ByteBufCodecs.VAR_INT, Payload::y, ByteBufCodecs.VAR_INT, Payload::z, ByteBufCodecs.BOOL, Payload::underground, Payload::new);

		@Override
		public Type<Payload> type() {
			return TYPE;
		}
	}

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(Payload.TYPE, Payload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Payload.TYPE, (payload, context) -> teleport(context.player(), payload));
	}

	private static void teleport(ServerPlayer player, Payload payload) {
		if (!player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
			return;
		}
		ServerLevel level = player.level();
		level.getChunk(payload.x() >> 4, payload.z() >> 4); // loads it, so the heights below are real
		int y = spot(level, payload.x(), payload.y(), payload.z(), payload.underground() || level.dimensionType().hasCeiling());
		level.getServer().getCommands().performPrefixedCommand(player.createCommandSourceStack(),
			"tp @s " + payload.x() + ".5 " + y + " " + payload.z() + ".5");
	}

	/** The height to stand at: never inside a block. */
	public static int spot(ServerLevel level, int x, int hint, int z, boolean underground) {
		if (underground) {
			for (int d = 0; d <= SEARCH; d++) {
				for (int y : new int[] {hint - d, hint + d}) {
					if (y > level.getMinY() && y < level.getMaxY() - 1 && standable(level, new BlockPos(x, y, z))) {
						return y;
					}
				}
			}
		}
		return level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
	}

	/** A solid floor and two blocks of room without lava. */
	static boolean standable(ServerLevel level, BlockPos feet) {
		BlockPos floor = feet.below();
		return level.getBlockState(floor).isFaceSturdy(level, floor, net.minecraft.core.Direction.UP)
			&& room(level, feet) && room(level, feet.above());
	}

	private static boolean room(ServerLevel level, BlockPos pos) {
		return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && !level.getFluidState(pos).is(FluidTags.LAVA);
	}
}

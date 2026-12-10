package dev.hemicraft.logistics.quarry;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * Marks a quarry area: three landmarks in an L (one corner, one along X, one along Z, same height, at most
 * {@link #RANGE} blocks apart). Right-click shows the outline; a quarry placed next to one of them uses the area.
 */
public class LandmarkBlock extends BaseTorchBlock {
	public static final int RANGE = 64;
	public static final String FOUND = "message.hemicraft.landmark.area";
	public static final String MISSING = "message.hemicraft.landmark.missing";
	private static final DustParticleOptions LASER = new DustParticleOptions(0xD02020, 1.0F);

	/** Frame outline (inclusive) at height {@code y} and the landmarks that define it. */
	/**
	 * A marked area: the footprint from three landmarks at height {@code y}, and the height range [minY, maxY] from an
	 * optional fourth landmark straight above or below one of them (only the filler uses the height).
	 */
	public record Area(int minX, int minZ, int maxX, int maxZ, int y, List<BlockPos> markers, int minY, int maxY) {
		public int sizeX() {
			return maxX - minX + 1;
		}

		public int sizeZ() {
			return maxZ - minZ + 1;
		}
	}

	public LandmarkBlock(Properties properties) {
		super(properties);
	}

	/** The area marked with the landmark at {@code pos}, or null without partners or when it is too small. */
	public static @Nullable Area findArea(Level level, BlockPos pos) {
		if (!(level.getBlockState(pos).getBlock() instanceof LandmarkBlock)) {
			return null;
		}
		BlockPos alongX = partner(level, pos, Direction.EAST);
		if (alongX == null) {
			alongX = partner(level, pos, Direction.WEST);
		}
		BlockPos alongZ = partner(level, pos, Direction.SOUTH);
		if (alongZ == null) {
			alongZ = partner(level, pos, Direction.NORTH);
		}
		if (alongX == null || alongZ == null) {
			return null;
		}
		int minX = Math.min(pos.getX(), alongX.getX());
		int maxX = Math.max(pos.getX(), alongX.getX());
		int minZ = Math.min(pos.getZ(), alongZ.getZ());
		int maxZ = Math.max(pos.getZ(), alongZ.getZ());
		if (maxX - minX < 2 || maxZ - minZ < 2) {
			return null;
		}
		List<BlockPos> markers = new java.util.ArrayList<>(List.of(pos, alongX, alongZ));
		int minY = pos.getY();
		int maxY = pos.getY();
		for (BlockPos corner : List.of(pos, alongX, alongZ)) {
			BlockPos vertical = partner(level, corner, Direction.UP);
			if (vertical == null) {
				vertical = partner(level, corner, Direction.DOWN);
			}
			if (vertical != null) {
				markers.add(vertical);
				minY = Math.min(minY, vertical.getY());
				maxY = Math.max(maxY, vertical.getY());
				break;
			}
		}
		return new Area(minX, minZ, maxX, maxZ, pos.getY(), List.copyOf(markers), minY, maxY);
	}

	private static @Nullable BlockPos partner(Level level, BlockPos pos, Direction direction) {
		for (int distance = 1; distance <= RANGE; distance++) {
			BlockPos next = pos.relative(direction, distance);
			if (level.getBlockState(next).getBlock() instanceof LandmarkBlock) {
				return next;
			}
		}
		return null;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel server) {
			Area area = findArea(level, pos);
			if (area == null) {
				player.sendOverlayMessage(Component.translatable(MISSING, RANGE));
			} else {
				outline(server, area);
				player.sendOverlayMessage(Component.translatable(FOUND, area.sizeX(), area.sizeZ()));
			}
		}
		return InteractionResult.SUCCESS;
	}

	/** Red dust along the four edges, like the laser between landmarks. */
	private static void outline(ServerLevel level, Area area) {
		double y = area.y() + 0.5;
		for (int x = area.minX(); x <= area.maxX(); x++) {
			level.sendParticles(LASER, x + 0.5, y, area.minZ() + 0.5, 1, 0, 0, 0, 0);
			level.sendParticles(LASER, x + 0.5, y, area.maxZ() + 0.5, 1, 0, 0, 0, 0);
		}
		for (int z = area.minZ(); z <= area.maxZ(); z++) {
			level.sendParticles(LASER, area.minX() + 0.5, y, z + 0.5, 1, 0, 0, 0, 0);
			level.sendParticles(LASER, area.maxX() + 0.5, y, z + 0.5, 1, 0, 0, 0, 0);
		}
	}
}

package dev.hemicraft.logistics.quarry;

import dev.hemicraft.core.Protection;
import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.core.config.CommonConfig;
import dev.hemicraft.logistics.LogisticsContent;
import dev.hemicraft.machine.HorizontalMachineBlock;
import dev.hemicraft.machine.MachineBlockEntity;
import dev.hemicraft.machine.MachineLayout;
import dev.hemicraft.machine.MachineMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Digs out a rectangular area down to bedrock. It first builds a frame around the area at its own height, then mines
 * the inside layer by layer from the frame down. The area is marked with landmarks next to the quarry, or by default
 * an {@link #DEFAULT_SIZE}-block square (frame included) behind it. Drops go into neighbouring inventories or pipes,
 * then into a 9-slot buffer; a full buffer pauses the quarry. While it works it keeps its chunks loaded
 * (config {@code logistics.quarryChunkLoading}).
 */
public class QuarryBlockEntity extends MachineBlockEntity {
	public static final int DEFAULT_SIZE = 11;
	/** Most EU per tick the drill draws. */
	public static final long MAX_DRAW = 64;
	public static final long FRAME_COST = 50;
	/** Air and fluid positions skipped per tick at most. */
	private static final int SKIPS_PER_TICK = 256;
	private static final int FLUSH_INTERVAL = 10;
	/** Ticks between drill position updates sent to clients (the client renderer smooths the movement). */
	private static final int SYNC_INTERVAL = 4;

	public enum Stage { NEW, FRAME, MINE, DONE }

	private Stage stage = Stage.NEW;
	private int minX;
	private int minZ;
	private int maxX;
	private int maxZ;
	private int frameY;
	private int cursorX;
	private int cursorY;
	private int cursorZ;
	private long drill;
	private boolean chunksForced;
	private long syncedDrill = Long.MIN_VALUE;
	/** Client only: where the drill head is drawn, eased towards {@link #cursor()} (see the quarry renderer). */
	public double @Nullable [] shownDrill;
	public long shownAt;

	public QuarryBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state, 10_000, EnergyTier.MV, EnergyTier.MV.packet(), EnergyTier.ULV, 0);
	}

	@Override
	public MachineLayout layout() {
		return LogisticsContent.QUARRY_LAYOUT;
	}

	@Override
	protected MenuType<MachineMenu> menuType() {
		return LogisticsContent.QUARRY_MENU;
	}

	@Override
	protected boolean acceptsInput(int slot, ItemStack stack) {
		return false;
	}

	public Stage stage() {
		return stage;
	}

	/** Frame outline: min x, min z, max x, max z, y. */
	public int[] area() {
		return new int[] {minX, minZ, maxX, maxZ, frameY};
	}

	/** Next position the drill looks at while mining, or null in the other stages. */
	public @Nullable BlockPos cursor() {
		return stage == Stage.MINE ? new BlockPos(cursorX, cursorY, cursorZ) : null;
	}

	/** The nine result slots; the upgrades follow them. */
	private java.util.List<ItemStack> buffer() {
		return items.subList(0, 9);
	}

	@Override
	protected void tick(ServerLevel level) {
		if (level.getGameTime() % FLUSH_INTERVAL == 0) {
			Drill.flush(level, worldPosition, buffer());
		}
		if (stage == Stage.NEW) {
			chooseArea(level);
		}
		boolean working = false;
		if (stage != Stage.DONE && !Drill.full(buffer())) {
			forceChunks(level, CommonConfig.get().logistics.quarryChunkLoading);
			working = stage == Stage.FRAME ? buildFrame(level) : mine(level);
		}
		if (stage == Stage.DONE) {
			forceChunks(level, false);
		}
		setActive(level, working);
		if (!working) {
			rate = 0;
		}
		long drillKey = stage == Stage.MINE ? BlockPos.asLong(cursorX, cursorY, cursorZ) : stage.ordinal();
		if (drillKey != syncedDrill && level.getGameTime() % SYNC_INTERVAL == 0) {
			syncedDrill = drillKey;
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	private void chooseArea(ServerLevel level) {
		LandmarkBlock.Area area = null;
		for (Direction direction : Direction.values()) {
			area = LandmarkBlock.findArea(level, worldPosition.relative(direction));
			if (area != null) {
				break;
			}
		}
		if (area != null) {
			minX = area.minX();
			minZ = area.minZ();
			maxX = area.maxX();
			maxZ = area.maxZ();
			frameY = area.y();
			for (BlockPos marker : area.markers()) {
				level.destroyBlock(marker, true);
			}
		} else {
			Direction back = getBlockState().getValue(HorizontalMachineBlock.FACING).getOpposite();
			Direction side = back.getClockWise();
			BlockPos near = worldPosition.relative(back);
			BlockPos a = near.relative(side, DEFAULT_SIZE / 2);
			BlockPos b = near.relative(back, DEFAULT_SIZE - 1).relative(side.getOpposite(), DEFAULT_SIZE / 2);
			minX = Math.min(a.getX(), b.getX());
			maxX = Math.max(a.getX(), b.getX());
			minZ = Math.min(a.getZ(), b.getZ());
			maxZ = Math.max(a.getZ(), b.getZ());
			frameY = worldPosition.getY();
		}
		cursorX = minX + 1;
		cursorY = frameY;
		cursorZ = minZ + 1;
		stage = Stage.FRAME;
		setChanged();
	}

	private boolean onFrame(int x, int z) {
		return (x == minX || x == maxX) && z >= minZ && z <= maxZ || (z == minZ || z == maxZ) && x >= minX && x <= maxX;
	}

	/** Finds the next frame position that is not a frame yet; clears it first if something is in the way. */
	private boolean buildFrame(ServerLevel level) {
		for (int x = minX; x <= maxX; x++) {
			for (int z = minZ; z <= maxZ; z++) {
				if (!onFrame(x, z)) {
					continue;
				}
				BlockPos pos = new BlockPos(x, frameY, z);
				BlockState state = level.getBlockState(pos);
				if (state.is(LogisticsContent.FRAME) || pos.equals(worldPosition) || Drill.unbreakable(level, pos, state)
						|| !Protection.mayChange(level, this, pos)) {
					continue;
				}
				if (!state.canBeReplaced()) {
					return spend(Drill.cost(level, pos, state), () -> Drill.output(level, worldPosition, buffer(), Drill.mine(level, pos, state)));
				}
				return spend(FRAME_COST, () -> level.setBlock(pos, LogisticsContent.FRAME.defaultBlockState(), Block.UPDATE_ALL));
			}
		}
		stage = Stage.MINE;
		setChanged();
		return true;
	}

	/** Mines the next block inside the frame, skipping air, fluids and unbreakable blocks. */
	private boolean mine(ServerLevel level) {
		for (int skips = 0; skips < SKIPS_PER_TICK; skips++) {
			if (cursorY < level.getMinY()) {
				stage = Stage.DONE;
				setChanged();
				return false;
			}
			BlockPos pos = new BlockPos(cursorX, cursorY, cursorZ);
			BlockState state = level.getBlockState(pos);
			if (Drill.breakable(level, pos, state) && !state.is(LogisticsContent.FRAME) && !pos.equals(worldPosition)
					&& Protection.mayChange(level, this, pos)) {
				return spend(Drill.cost(level, pos, state), () -> {
					Drill.output(level, worldPosition, buffer(), Drill.mine(level, pos, state));
					advance();
				});
			}
			advance();
		}
		return true;
	}

	private void advance() {
		if (++cursorX >= maxX) {
			cursorX = minX + 1;
			if (++cursorZ >= maxZ) {
				cursorZ = minZ + 1;
				cursorY--;
			}
		}
		setChanged();
	}

	/** Draws energy into the drill until it holds {@code cost}, then runs {@code action}. */
	private boolean spend(long cost, Runnable action) {
		cost = upgrades().cost(cost);
		if (drill < cost) {
			long draw = Math.min(upgrades().draw(MAX_DRAW), Math.min(cost - drill, energy.stored()));
			if (draw <= 0 || !energy.consume(draw)) {
				return false;
			}
			drill += draw;
			rate = (int) (draw * 10);
		}
		if (drill >= cost) {
			drill -= cost;
			action.run();
		}
		return true;
	}

	private void forceChunks(ServerLevel level, boolean force) {
		if (chunksForced == force || stage == Stage.NEW) {
			return;
		}
		int fromX = SectionPos.blockToSectionCoord(Math.min(minX, worldPosition.getX()));
		int toX = SectionPos.blockToSectionCoord(Math.max(maxX, worldPosition.getX()));
		int fromZ = SectionPos.blockToSectionCoord(Math.min(minZ, worldPosition.getZ()));
		int toZ = SectionPos.blockToSectionCoord(Math.max(maxZ, worldPosition.getZ()));
		for (int cx = fromX; cx <= toX; cx++) {
			for (int cz = fromZ; cz <= toZ; cz++) {
				level.setChunkForced(cx, cz, force);
			}
		}
		chunksForced = force;
		setChanged();
	}

	/** Breaking the quarry releases its chunks and takes its frame down. */
	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);
		if (level instanceof ServerLevel server && stage != Stage.NEW) {
			forceChunks(server, false);
			for (int x = minX; x <= maxX; x++) {
				for (int z = minZ; z <= maxZ; z++) {
					BlockPos frame = new BlockPos(x, frameY, z);
					if (onFrame(x, z) && server.getBlockState(frame).is(LogisticsContent.FRAME)) {
						server.setBlock(frame, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
					}
				}
			}
		}
	}

	@Override
	public ClientboundBlockEntityDataPacket getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveCustomOnly(registries);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		stage = Stage.values()[Math.clamp(input.getIntOr("stage", 0), 0, Stage.values().length - 1)];
		int[] area = input.getIntArray("area").orElse(new int[0]);
		if (area.length == 5) {
			minX = area[0];
			minZ = area[1];
			maxX = area[2];
			maxZ = area[3];
			frameY = area[4];
		}
		int[] cursor = input.getIntArray("cursor").orElse(new int[0]);
		if (cursor.length == 3) {
			cursorX = cursor[0];
			cursorY = cursor[1];
			cursorZ = cursor[2];
		}
		drill = input.getLongOr("drill", 0);
		chunksForced = input.getBooleanOr("chunks_forced", false);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("stage", stage.ordinal());
		output.putIntArray("area", area());
		output.putIntArray("cursor", new int[] {cursorX, cursorY, cursorZ});
		output.putLong("drill", drill);
		output.putBoolean("chunks_forced", chunksForced);
	}
}

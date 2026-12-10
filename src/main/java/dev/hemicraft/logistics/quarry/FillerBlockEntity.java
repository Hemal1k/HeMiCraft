package dev.hemicraft.logistics.quarry;

import dev.hemicraft.core.Protection;
import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.logistics.LogisticsContent;
import dev.hemicraft.machine.MachineBlockEntity;
import dev.hemicraft.machine.MachineLayout;
import dev.hemicraft.machine.MachineMenu;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * BuildCraft filler (ADR-0026): works through the box marked by landmarks next to it (three for the footprint, an
 * optional fourth above or below one of them for the height) and builds or clears it by {@link FillerPattern}, using
 * the blocks in its nine slots. Removed blocks go to neighbouring inventories or drop on top. The screen button cycles
 * the pattern and restarts the run.
 */
public class FillerBlockEntity extends MachineBlockEntity {
	public static final long MAX_DRAW = 64;
	public static final long PLACE_COST = 25;
	/** Cells checked per tick while looking for the next one with work. */
	private static final int SCAN_BUDGET = 256;
	private static final List<ItemStack> NO_BUFFER = List.of();

	private boolean hasArea;
	private int minX;
	private int minY;
	private int minZ;
	private int maxX;
	private int maxY;
	private int maxZ;
	private long cursor;
	private long drill;
	private boolean done;

	public FillerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state, 10_000, EnergyTier.MV, EnergyTier.MV.packet(), EnergyTier.ULV, 0);
	}

	@Override
	public MachineLayout layout() {
		return LogisticsContent.FILLER_LAYOUT;
	}

	@Override
	protected MenuType<MachineMenu> menuType() {
		return LogisticsContent.FILLER_MENU;
	}

	@Override
	protected boolean acceptsInput(int slot, ItemStack stack) {
		return stack.getItem() instanceof BlockItem;
	}

	public FillerPattern pattern() {
		return FillerPattern.of(mode);
	}

	public void setPattern(FillerPattern pattern) {
		mode = pattern.ordinal();
		restart();
	}

	public boolean done() {
		return done;
	}

	public boolean hasArea() {
		return hasArea;
	}

	private void restart() {
		cursor = 0;
		done = false;
		progress = 0;
		setChanged();
	}

	@Override
	public void saveSettings(ValueOutput output) {
		super.saveSettings(output);
		output.putInt("pattern", pattern().ordinal());
	}

	@Override
	public void loadSettings(ValueInput input) {
		super.loadSettings(input);
		input.getInt("pattern").ifPresent(ordinal -> setPattern(FillerPattern.of(ordinal)));
	}

	@Override
	public boolean onButton(Player player, int id) {
		if (id != BUTTON_REDSTONE) {
			return false;
		}
		setPattern(pattern().next());
		return true;
	}

	@Override
	protected void tick(ServerLevel level) {
		if (!hasArea) {
			chooseArea(level);
		}
		boolean working = hasArea && !done && work(level);
		setActive(level, working);
		if (!working) {
			rate = 0;
		}
	}

	private void chooseArea(ServerLevel level) {
		for (Direction direction : Direction.values()) {
			LandmarkBlock.Area area = LandmarkBlock.findArea(level, worldPosition.relative(direction));
			if (area != null) {
				minX = area.minX();
				maxX = area.maxX();
				minZ = area.minZ();
				maxZ = area.maxZ();
				minY = area.minY();
				maxY = area.maxY();
				hasArea = true;
				for (BlockPos marker : area.markers()) {
					level.destroyBlock(marker, true);
				}
				restart();
				return;
			}
		}
	}

	private long volume() {
		return (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
	}

	/** Cell number {@code index} in walking order: layer by layer (top down if the pattern says so), rows along x. */
	private BlockPos cell(long index) {
		int sizeX = maxX - minX + 1;
		int sizeZ = maxZ - minZ + 1;
		long layer = index / ((long) sizeX * sizeZ);
		long inLayer = index % ((long) sizeX * sizeZ);
		int y = pattern().topDown ? maxY - (int) layer : minY + (int) layer;
		return new BlockPos(minX + (int) (inLayer % sizeX), y, minZ + (int) (inLayer / sizeX));
	}

	private boolean work(ServerLevel level) {
		long volume = volume();
		FillerPattern pattern = pattern();
		for (int checked = 0; checked < SCAN_BUDGET && cursor < volume; checked++) {
			BlockPos pos = cell(cursor);
			BlockState state = level.getBlockState(pos);
			FillerPattern.Action action = pattern.action(pos.getX(), pos.getY(), pos.getZ(), minX, minY, minZ, maxX, maxY, maxZ);
			if (pos.equals(worldPosition)) {
				action = FillerPattern.Action.NONE;
			}
			if (action == FillerPattern.Action.PLACE && state.canBeReplaced() && Protection.mayChange(level, this, pos)) {
				int slot = blockSlot();
				if (slot < 0) {
					return false;
				}
				return spend(PLACE_COST, () -> place(level, pos, slot));
			}
			if (action == FillerPattern.Action.REMOVE && !state.isAir() && state.getFluidState().isEmpty()
				&& Drill.breakable(level, pos, state) && Protection.mayChange(level, this, pos)) {
				return spend(Drill.cost(level, pos, state), () -> {
					Drill.output(level, worldPosition, NO_BUFFER, Drill.mine(level, pos, state));
					cursor++;
				});
			}
			cursor++;
		}
		progress = (int) (cursor * 1000 / Math.max(1, volume));
		if (cursor >= volume) {
			done = true;
			setChanged();
		}
		return false;
	}

	private int blockSlot() {
		for (int slot = 0; slot < 9; slot++) {
			if (items.get(slot).getItem() instanceof BlockItem) {
				return slot;
			}
		}
		return -1;
	}

	private void place(ServerLevel level, BlockPos pos, int slot) {
		ItemStack stack = items.get(slot);
		if (!(stack.getItem() instanceof BlockItem item)) {
			return;
		}
		BlockState state = item.getBlock().defaultBlockState();
		if (state.canSurvive(level, pos)) {
			level.setBlock(pos, state, Block.UPDATE_ALL);
			stack.shrink(1);
		}
		cursor++;
	}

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
			progress = (int) (cursor * 1000 / Math.max(1, volume()));
			setChanged();
		}
		return true;
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		hasArea = input.getBooleanOr("has_area", false);
		minX = input.getIntOr("min_x", 0);
		minY = input.getIntOr("min_y", 0);
		minZ = input.getIntOr("min_z", 0);
		maxX = input.getIntOr("max_x", 0);
		maxY = input.getIntOr("max_y", 0);
		maxZ = input.getIntOr("max_z", 0);
		cursor = input.getLongOr("cursor", 0);
		drill = input.getLongOr("drill", 0);
		done = input.getBooleanOr("done", false);
		mode = input.getIntOr("pattern", 0);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putBoolean("has_area", hasArea);
		output.putInt("min_x", minX);
		output.putInt("min_y", minY);
		output.putInt("min_z", minZ);
		output.putInt("max_x", maxX);
		output.putInt("max_y", maxY);
		output.putInt("max_z", maxZ);
		output.putLong("cursor", cursor);
		output.putLong("drill", drill);
		output.putBoolean("done", done);
		output.putInt("pattern", mode);
	}
}

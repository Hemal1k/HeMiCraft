package dev.hemicraft.energy.monitor;

import dev.hemicraft.energy.EnergyContent;
import dev.hemicraft.energy.net.EnergyGrid;
import dev.hemicraft.energy.net.EnergyNets;
import dev.hemicraft.energy.storage.StorageBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Measures every tick, keeps one value for every second of the last two minutes and every minute of the last two hours. */
public final class EnergyMonitorBlockEntity extends BlockEntity implements MenuProvider {
	private static final int SECOND = 20;

	private final EnergyHistory seconds = new EnergyHistory();
	private final EnergyHistory minutes = new EnergyHistory();
	private boolean connected;
	private long stored;
	private long capacity;
	private long produced;
	private long consumed;
	private int ticks;

	public EnergyMonitorBlockEntity(BlockPos pos, BlockState state) {
		super(EnergyContent.ENERGY_MONITOR_ENTITY, pos, state);
	}

	void tick(ServerLevel level) {
		EnergyGrid grid = null;
		for (Direction side : Direction.values()) {
			if (grid == null) {
				grid = EnergyNets.get(level).grid(worldPosition.relative(side));
			}
		}
		if (grid != null) {
			produced += grid.produced();
			consumed += grid.consumed();
		}
		if (++ticks < SECOND) {
			return;
		}
		int signal = signal();
		connected = grid != null;
		stored = 0;
		capacity = 0;
		if (grid != null) {
			for (BlockPos pos : grid.relays()) {
				if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof StorageBlockEntity storage) {
					stored += storage.energy().stored();
					capacity += storage.energy().capacity();
				}
			}
		}
		// tenths of EU/t
		seconds.add((int) Math.min(Integer.MAX_VALUE, produced * 10 / SECOND), (int) Math.min(Integer.MAX_VALUE, consumed * 10 / SECOND),
			capacity == 0 ? 0 : (int) (stored * 1000 / capacity));
		if (seconds.added() % 60 == 0) {
			minutes.add(seconds.average(0, 60), seconds.average(1, 60), seconds.average(2, 1));
			setChanged();
		}
		produced = 0;
		consumed = 0;
		ticks = 0;
		if (signal != signal()) {
			level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
		}
	}

	/** 0 to 15 for the energy in the storage blocks; at least 1 when there is some. */
	int signal() {
		return stored == 0 || capacity == 0 ? 0 : (int) (1 + stored * 14 / capacity);
	}

	public EnergyReading reading(int menu) {
		return new EnergyReading(menu, connected, stored, capacity, seconds.values(), minutes.values());
	}

	@Override
	public Component getDisplayName() {
		return getBlockState().getBlock().getName();
	}

	@Override
	public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
		return new EnergyMonitorMenu(containerId, this, player);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		input.getIntArray("minutes").ifPresent(minutes::load);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putIntArray("minutes", minutes.values());
	}
}

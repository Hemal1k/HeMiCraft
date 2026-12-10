package dev.hemicraft.energy.net;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;

/**
 * Everything that exchanges energy: nets end at storage blocks and transformers, a grid goes on behind them. Exists until
 * the nets change.
 */
public final class EnergyGrid {
	final List<EnergyNets.Net> nets = new ArrayList<>();
	final Set<BlockPos> relays = new HashSet<>();

	EnergyGrid() {
	}

	/** EU taken from generators in the last tick. */
	public long produced() {
		return nets.stream().mapToLong(net -> net.last.produced).sum();
	}

	/** EU that reached machines (not storage blocks and transformers) in the last tick. */
	public long consumed() {
		return nets.stream().mapToLong(net -> net.last.consumed).sum();
	}

	/** Storage blocks and transformers. */
	public Set<BlockPos> relays() {
		return relays;
	}
}

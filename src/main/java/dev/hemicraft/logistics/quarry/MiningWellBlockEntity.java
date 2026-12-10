package dev.hemicraft.logistics.quarry;

import dev.hemicraft.core.Protection;
import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.logistics.LogisticsContent;
import dev.hemicraft.machine.MachineBlockEntity;
import dev.hemicraft.machine.MachineLayout;
import dev.hemicraft.machine.MachineMenu;
import dev.hemicraft.tools.ScannerItem;
import java.util.List;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.core.BlockPos;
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
 * Digs straight down, laying mining pipe behind it, until it reaches bedrock. Cheaper and slower than the quarry and
 * LV powered. Drops go into neighbouring inventories or pipes, then into a 4-slot buffer. Breaking the well pulls its
 * pipe back up. It replaces the IC2 miner: with a charged OD/OV scanner in its scanner slot it also mines the ores
 * ({@code c:ores}) within the scanner's radius on every level the pipe reaches, paying the scanner's EU per ore.
 */
public class MiningWellBlockEntity extends MachineBlockEntity {
	public static final long MAX_DRAW = 16;
	public static final long PIPE_COST = 10;
	private static final int FLUSH_INTERVAL = 10;
	public static final int BUFFER = 4;
	public static final int SCANNER_SLOT = 4;

	private long drill;
	private boolean done;

	public MiningWellBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state, 2_000, EnergyTier.LV, EnergyTier.LV.packet(), EnergyTier.ULV, 0);
	}

	@Override
	public MachineLayout layout() {
		return LogisticsContent.MINING_WELL_LAYOUT;
	}

	@Override
	protected MenuType<MachineMenu> menuType() {
		return LogisticsContent.MINING_WELL_MENU;
	}

	@Override
	protected boolean acceptsInput(int slot, ItemStack stack) {
		return slot == SCANNER_SLOT && stack.getItem() instanceof ScannerItem;
	}

	private List<ItemStack> buffer() {
		return items.subList(0, BUFFER);
	}

	public boolean done() {
		return done;
	}

	@Override
	protected void tick(ServerLevel level) {
		if (level.getGameTime() % FLUSH_INTERVAL == 0) {
			Drill.flush(level, worldPosition, buffer());
		}
		boolean working = !done && !Drill.full(buffer()) && dig(level);
		setActive(level, working);
		if (!working) {
			rate = 0;
		}
	}

	private boolean dig(ServerLevel level) {
		BlockPos pos = worldPosition.below();
		while (level.getBlockState(pos).is(LogisticsContent.MINING_PIPE)) {
			pos = pos.below();
		}
		if (!pos.equals(worldPosition.below())) {
			BlockPos ore = findOre(level, pos.above());
			if (ore != null) {
				BlockState oreState = level.getBlockState(ore);
				ItemStack scanner = items.get(SCANNER_SLOT);
				ScannerItem item = (ScannerItem) scanner.getItem();
				return spend(Drill.cost(level, ore, oreState), () -> {
					item.use(scanner, null, item.cost());
					Drill.output(level, worldPosition, buffer(), Drill.mine(level, ore, oreState));
				});
			}
		}
		BlockState state = level.getBlockState(pos);
		if (pos.getY() < level.getMinY() || Drill.unbreakable(level, pos, state) || !Protection.mayChange(level, this, pos)) {
			done = true;
			setChanged();
			return false;
		}
		BlockPos target = pos;
		if (!Drill.breakable(level, pos, state)) {
			return spend(PIPE_COST, () -> layPipe(level, target));
		}
		return spend(Drill.cost(level, pos, state) + PIPE_COST, () -> {
			Drill.output(level, worldPosition, buffer(), Drill.mine(level, target, state));
			layPipe(level, target);
		});
	}

	/** The nearest ore in the scanner's radius on the level of the pipe end, if a charged scanner is installed. */
	private @Nullable BlockPos findOre(ServerLevel level, BlockPos pipeEnd) {
		ItemStack scanner = items.get(SCANNER_SLOT);
		if (!(scanner.getItem() instanceof ScannerItem item) || !item.canUse(scanner, null, item.cost())) {
			return null;
		}
		BlockPos found = null;
		int best = Integer.MAX_VALUE;
		int radius = item.radius();
		for (int x = -radius; x <= radius; x++) {
			for (int z = -radius; z <= radius; z++) {
				BlockPos pos = pipeEnd.offset(x, 0, z);
				BlockState state = level.getBlockState(pos);
				int distance = x * x + z * z;
				if (distance < best && state.is(ConventionalBlockTags.ORES) && Drill.breakable(level, pos, state)
						&& Protection.mayChange(level, this, pos)) {
					found = pos;
					best = distance;
				}
			}
		}
		return found;
	}

	private static void layPipe(ServerLevel level, BlockPos pos) {
		level.setBlock(pos, LogisticsContent.MINING_PIPE.defaultBlockState(), Block.UPDATE_ALL);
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
			setChanged();
		}
		return true;
	}

	/** Breaking the well pulls its pipe back up. */
	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);
		if (level instanceof ServerLevel server) {
			BlockPos pipe = pos.below();
			while (server.getBlockState(pipe).is(LogisticsContent.MINING_PIPE)) {
				server.setBlock(pipe, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
				pipe = pipe.below();
			}
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		drill = input.getLongOr("drill", 0);
		done = input.getBooleanOr("done", false);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putLong("drill", drill);
		output.putBoolean("done", done);
	}
}

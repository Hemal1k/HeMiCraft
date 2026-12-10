package dev.hemicraft.processing.plant;

import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.energy.net.EnergyNets;
import dev.hemicraft.machine.HorizontalMachineBlock;
import dev.hemicraft.machine.MachineLayout;
import dev.hemicraft.machine.MachineMenu;
import dev.hemicraft.machine.ProcessingMachineBlockEntity;
import dev.hemicraft.machine.recipe.MachineRecipeKind;
import dev.hemicraft.processing.ProcessingContent;
import dev.hemicraft.processing.RecipeMachineBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalItemTags;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * The front of a building of 3 x 3 x 3 blocks (ADR-0060). It does the work of the machine in its middle, 16 times at once,
 * at twice the speed and for twice the energy; with a macerator it makes three dusts of an ore.
 */
public class PlantBlockEntity extends ProcessingMachineBlockEntity {
	public static final int CAPACITY = 50_000;
	public static final int PARALLEL = 16;
	private static final int CHECK_INTERVAL = 20;

	private @Nullable ProcessingMachineBlockEntity core;
	private List<BlockPos> ports = List.of();
	private int sinceCheck = CHECK_INTERVAL;

	public PlantBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state, CAPACITY, EnergyTier.HV);
	}

	@Override
	public MachineLayout layout() {
		return ProcessingContent.LAYOUT;
	}

	@Override
	protected MenuType<MachineMenu> menuType() {
		return ProcessingContent.MENU;
	}

	/** The middle of the building. */
	public BlockPos middle() {
		return worldPosition.relative(getBlockState().getValue(HorizontalMachineBlock.FACING).getOpposite());
	}

	public boolean complete() {
		return core != null;
	}

	/** Looks at the building now; returns whether it is complete. */
	public boolean check(ServerLevel level) {
		sinceCheck = 0;
		BlockPos middle = middle();
		ProcessingMachineBlockEntity found = PlantHull.missing(level, worldPosition, middle).isEmpty()
			&& level.getBlockEntity(middle) instanceof ProcessingMachineBlockEntity machine && machine.oneInput() ? machine : null;
		List<BlockPos> foundPorts = new ArrayList<>();
		if (found != null) {
			for (BlockPos pos : PlantHull.faces(worldPosition, middle)) {
				if (level.getBlockEntity(pos) instanceof PlantPortBlockEntity port) {
					port.plant = worldPosition;
					foundPorts.add(pos);
				}
			}
		}
		if (found != core || !foundPorts.equals(ports)) {
			List<BlockPos> touched = new ArrayList<>(ports);
			touched.addAll(foundPorts);
			core = found;
			ports = foundPorts;
			onContentsChanged();
			for (BlockPos pos : touched) {
				level.getBlockState(pos).updateNeighbourShapes(level, pos, Block.UPDATE_CLIENTS);
			}
			EnergyNets.markDirty(level);
		}
		return complete();
	}

	@Override
	protected void tick(ServerLevel level) {
		if (++sinceCheck >= CHECK_INTERVAL) {
			check(level);
		}
		super.tick(level);
	}

	@Override
	protected Iterable<BlockPos> doors() {
		return ports;
	}

	@Override
	protected boolean inside(BlockPos pos) {
		return pos.distChessboard(middle()) <= 1;
	}

	@Override
	protected boolean canWork(ServerLevel level) {
		return core != null && !core.isRemoved();
	}

	@Override
	public int baseTime() {
		return core == null ? 1 : core.baseTime() / 2;
	}

	@Override
	public long baseEnergyPerTick() {
		return core == null ? 0 : core.baseEnergyPerTick() * PARALLEL * 4;
	}

	@Override
	protected int[] inputSlots() {
		return ProcessingContent.INPUT_SLOTS;
	}

	@Override
	protected int outputSlot() {
		return ProcessingContent.OUTPUT_SLOT;
	}

	@Override
	protected int dischargeSlot() {
		return ProcessingContent.DISCHARGE_SLOT;
	}

	@Override
	protected int[] upgradeSlots() {
		return ProcessingContent.UPGRADE_SLOTS;
	}

	@Override
	protected boolean acceptsAutomated(int slot, ItemStack stack) {
		return core != null && level instanceof ServerLevel server && core.operationFor(server, stack.copyWithCount(stack.getMaxStackSize())) != null;
	}

	@Override
	protected @Nullable Operation findOperation(ServerLevel level) {
		ItemStack input = getItem(ProcessingContent.INPUT_SLOT);
		Operation one = core == null || input.isEmpty() ? null : core.operationFor(level, input);
		if (one == null) {
			return null;
		}
		int made = one.result().getCount();
		boolean ore = core instanceof RecipeMachineBlockEntity machine && machine.kind() == MachineRecipeKind.MACERATING
			&& (input.is(ConventionalItemTags.ORES) || input.is(ConventionalItemTags.RAW_MATERIALS));
		if (ore) {
			made = made * 3 / 2;
		}
		int times = Math.min(PARALLEL, input.getCount() / Math.max(1, one.inputCounts()[0]));
		if (made > 0) {
			ItemStack output = getItem(ProcessingContent.OUTPUT_SLOT);
			times = Math.min(times, (one.result().getMaxStackSize() - output.getCount()) / made);
		}
		times = Math.max(1, times);
		// as much as that many single operations give on average
		float extra = one.secondary().getCount() * one.secondaryChance() * times;
		int extraCount = Math.max(1, (int) Math.ceil(extra - 0.001F));
		return new Operation(new int[] {one.inputCounts()[0] * times}, one.result().copyWithCount(made * times),
			one.secondary().copyWithCount(extraCount), extra / extraCount);
	}
}

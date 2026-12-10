package dev.hemicraft.logistics.pipe;

import dev.hemicraft.machine.Configurable;
import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.machine.EnergyBuffer;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.base.SingleFluidStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.storage.base.FilteringStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * One small tank per pipe. Every tick the pipe pushes up to its rate onward, split between the connected sides
 * that did not feed it recently, so fluid flows away from where it came from. Wooden pipes pull from the storages
 * next to them for EU; iron pipes have one output; diamond pipes sort by the fluid containers in their filter;
 * void pipes delete fluid.
 */
public class FluidPipeBlockEntity extends BlockEntity implements MenuProvider, AbstractPipeBlock.OutputSelectable, AbstractPipeBlock.Carrying,
		PipeCovers.Holder, Configurable {
	private final PipeCovers covers = new PipeCovers(this);

	public static final long DROPLETS_PER_MB = FluidConstants.BUCKET / 1000;
	/** Ticks between wooden pipe extractions. */
	public static final int EXTRACT_INTERVAL = 10;
	/** Most fluid one extraction pulls from one storage. */
	public static final long EXTRACT_AMOUNT = FluidConstants.BUCKET / 4;
	/** EU per extraction. */
	public static final long EU_PER_EXTRACT = 1;
	/** A side that fed the pipe within this many ticks gets nothing back. */
	public static final int INPUT_MEMORY = 20;
	private static final int SYNC_INTERVAL = 10;

	private final PipeType type;
	private final SingleFluidStorage tank;
	private final Map<Direction, Storage<FluidVariant>> sides = new EnumMap<>(Direction.class);
	private final long[] lastInput = new long[6];
	private final @Nullable EnergyBuffer energy;
	private final @Nullable PipeFilterContainer filter;
	private @Nullable Direction output;
	private int cooldown;
	private boolean lastCarrying;
	private long syncedAmount = -1;
	private FluidVariant syncedVariant = FluidVariant.blank();

	public FluidPipeBlockEntity(BlockEntityType<?> blockEntityType, BlockPos pos, BlockState state) {
		super(blockEntityType, pos, state);
		this.type = ((FluidPipeBlock) state.getBlock()).type();
		long capacity = type.fluidRate() * 10L * DROPLETS_PER_MB;
		this.tank = new SingleFluidStorage() {
			@Override
			protected long getCapacity(FluidVariant variant) {
				return capacity;
			}

			@Override
			protected void onFinalCommit() {
				setChanged();
			}
		};
		for (Direction direction : Direction.values()) {
			sides.put(direction, new SideStorage(direction));
		}
		this.energy = type.extracts()
			? new EnergyBuffer(64, EnergyTier.LV, EnergyTier.LV.packet(), EnergyTier.LV, 0, this,
				() -> level == null ? 0 : level.getGameTime(), this::setChanged)
			: null;
		this.filter = type.hasFilter() ? new PipeFilterContainer(this, type.filterSize()) : null;
	}

	@Override
	public boolean carrying() {
		return tank.amount > 0;
	}

	public PipeType type() {
		return type;
	}

	public SingleFluidStorage tank() {
		return tank;
	}

	/** What other blocks see on {@code side}: insert-only, remembering where fluid came from. */
	public Storage<FluidVariant> storage(@Nullable Direction side) {
		return side == null ? FilteringStorage.readOnlyOf(tank) : sides.get(side);
	}

	public @Nullable EnergyBuffer energy() {
		return energy;
	}

	public @Nullable Container filter() {
		return filter;
	}

	public @Nullable Direction output() {
		return output;
	}

	/** How full the pipe is, 0..1 (drives the renderer). */
	public float fill() {
		long capacity = tank.getCapacity();
		return capacity == 0 ? 0 : Math.min(1.0F, (float) tank.amount / capacity);
	}

	public boolean connected(Direction direction) {
		return getBlockState().getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(direction));
	}

	// --- Server -------------------------------------------------------------------------------------------------

	public void serverTick(ServerLevel level) {
		boolean carrying = carrying();
		if (carrying != lastCarrying) {
			lastCarrying = carrying;
			if (getBlockState().getValue(AbstractPipeBlock.GATE) == PipeGate.SENSOR) {
				level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
			}
		}
		if (AbstractPipeBlock.closed(level, worldPosition, getBlockState())) {
			return;
		}
		if (type == PipeType.VOID) {
			if (tank.amount > 0) {
				tank.amount = 0;
				tank.variant = FluidVariant.blank();
				setChanged();
			}
		} else {
			if (type.extracts() && --cooldown <= 0) {
				cooldown = EXTRACT_INTERVAL;
				extract(level);
			}
			if (!tank.isResourceBlank() && tank.amount > 0) {
				push(level);
			}
		}
		if (level.getGameTime() % SYNC_INTERVAL == 0 && (tank.amount != syncedAmount || !tank.variant.equals(syncedVariant))) {
			syncedAmount = tank.amount;
			syncedVariant = tank.variant;
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	private boolean isPipe(ServerLevel level, Direction direction) {
		return level.getBlockState(worldPosition.relative(direction)).getBlock() instanceof AbstractPipeBlock;
	}

	private void extract(ServerLevel level) {
		if (energy == null || energy.stored() < EU_PER_EXTRACT) {
			return;
		}
		long moved = 0;
		for (Direction direction : Direction.values()) {
			if (!connected(direction) || isPipe(level, direction)) {
				continue;
			}
			Storage<FluidVariant> source = FluidStorage.SIDED.find(level, worldPosition.relative(direction), direction.getOpposite());
			if (source != null) {
				moved += StorageUtil.move(source, tank, variant -> true, EXTRACT_AMOUNT, null);
			}
		}
		if (moved > 0) {
			energy.consume(EU_PER_EXTRACT);
		}
	}

	private void push(ServerLevel level) {
		List<Storage<FluidVariant>> targets = new ArrayList<>();
		for (Direction direction : targetSides(level)) {
			Storage<FluidVariant> target = FluidStorage.SIDED.find(level, worldPosition.relative(direction), direction.getOpposite());
			if (target != null) {
				targets.add(target);
			}
		}
		if (targets.isEmpty()) {
			return;
		}
		long budget = Math.min(tank.amount, type.fluidRate() * DROPLETS_PER_MB);
		long share = Math.max(1, budget / targets.size());
		for (Storage<FluidVariant> target : targets) {
			if (tank.amount <= 0) {
				break;
			}
			StorageUtil.move(tank, target, variant -> true, share, null);
		}
	}

	private List<Direction> targetSides(ServerLevel level) {
		long now = level.getGameTime();
		List<Direction> candidates = new ArrayList<>();
		for (Direction direction : Direction.values()) {
			long fed = lastInput[direction.ordinal()];
			if (!connected(direction) || fed != 0 && now - fed < INPUT_MEMORY) {
				continue;
			}
			if (type == PipeType.IRON && direction != output) {
				continue;
			}
			if (type.extracts() && !isPipe(level, direction)) {
				continue;
			}
			candidates.add(direction);
		}
		if (type != PipeType.DIAMOND || filter == null) {
			return candidates;
		}
		List<Direction> matching = new ArrayList<>();
		List<Direction> open = new ArrayList<>();
		for (Direction direction : candidates) {
			boolean empty = true;
			boolean match = false;
			for (int i = 0; i < 9; i++) {
				ItemStack entry = filter.getItem(direction.get3DDataValue() * 9 + i);
				if (!entry.isEmpty()) {
					empty = false;
					match |= tank.variant.equals(fluidOf(entry));
				}
			}
			if (match) {
				matching.add(direction);
			} else if (empty) {
				open.add(direction);
			}
		}
		return matching.isEmpty() ? open : matching;
	}

	/** The fluid a filter entry stands for (a bucket, bottle or any fluid container); blank if none. */
	public static FluidVariant fluidOf(ItemStack stack) {
		Storage<FluidVariant> storage = FluidStorage.ITEM.find(stack, ContainerItemContext.withConstant(stack));
		if (storage != null) {
			for (StorageView<FluidVariant> view : storage) {
				if (!view.isResourceBlank()) {
					return view.getResource();
				}
			}
		}
		return FluidVariant.blank();
	}

	@Override
	public void cycleOutput() {
		Direction[] all = Direction.values();
		int start = output == null ? -1 : output.ordinal();
		for (int i = 1; i <= all.length; i++) {
			Direction next = all[(start + i) % all.length];
			if (connected(next)) {
				output = next;
				break;
			}
		}
		setChanged();
	}

	/** Insert-only view of the tank for one side; marks the side as an input so nothing flows back. */
	private final class SideStorage extends FilteringStorage<FluidVariant> {
		private final Direction side;

		SideStorage(Direction side) {
			super(tank);
			this.side = side;
		}

		@Override
		protected boolean canExtract(FluidVariant resource) {
			return false;
		}

		@Override
		public long insert(FluidVariant resource, long maxAmount, TransactionContext transaction) {
			if (level != null && AbstractPipeBlock.closed(level, worldPosition, getBlockState())) {
				return 0;
			}
			long inserted = super.insert(resource, maxAmount, transaction);
			if (inserted > 0 && level != null) {
				long now = level.getGameTime();
				// simulated or aborted inserts must not turn the flow
				transaction.addOuterCloseCallback(result -> {
					if (result.wasCommitted()) {
						lastInput[side.ordinal()] = now;
					}
				});
			}
			return inserted;
		}
	}

	// --- Menu ---------------------------------------------------------------------------------------------------

	@Override
	public Component getDisplayName() {
		return Component.translatable(getBlockState().getBlock().getDescriptionId());
	}

	@Override
	public @Nullable AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
		return filter == null ? null : FilterMenu.open(containerId, inventory, filter);
	}

	// --- Settings card ------------------------------------------------------------------------------------------

	@Override
	public String settingsKind() {
		return "fluid_pipe." + type.id();
	}

	@Override
	public void saveSettings(ValueOutput output) {
		if (this.output != null) {
			output.putInt("output", this.output.get3DDataValue());
		}
		if (filter != null) {
			ContainerHelper.saveAllItems(output.child("filters"), filter.getItems());
		}
	}

	@Override
	public void loadSettings(ValueInput input) {
		input.getInt("output").map(Direction::from3DDataValue).filter(this::connected).ifPresent(side -> output = side);
		if (filter != null) {
			filter.getItems().clear();
			ContainerHelper.loadAllItems(input.childOrEmpty("filters"), filter.getItems());
		}
		setChanged();
	}

	// --- Persistence and sync -----------------------------------------------------------------------------------

	@Override
	public PipeCovers covers() {
		return covers;
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		covers.load(input);
		input.child("tank").ifPresent(tank::readValue);
		int side = input.getIntOr("output", -1);
		output = side < 0 ? null : Direction.from3DDataValue(side);
		if (energy != null) {
			energy.load(input);
		}
		if (filter != null) {
			filter.load(input);
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		covers.save(output);
		tank.writeValue(output.child("tank"));
		if (this.output != null) {
			output.putInt("output", this.output.get3DDataValue());
		}
		if (energy != null) {
			energy.save(output);
		}
		if (filter != null) {
			filter.save(output);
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
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		if (level != null) {
			covers.dropAll(level, pos);
		}
		if (level != null && filter != null) {
			filter.dropOwed(level, pos);
		}
	}
}

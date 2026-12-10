package dev.hemicraft.logistics.pipe;

import dev.hemicraft.machine.Configurable;
import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.machine.EnergyBuffer;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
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
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Moves {@link TravellingItem}s through one pipe. The server decides routes and hands items on; the client only
 * advances the positions between updates (an update is sent whenever an item enters, turns or leaves).
 */
public class PipeBlockEntity extends BlockEntity implements MenuProvider, AbstractPipeBlock.OutputSelectable, AbstractPipeBlock.Carrying,
		PipeCovers.Holder, Configurable {
	private final PipeCovers covers = new PipeCovers(this);

	/** EU needed per extracted item (wooden and emerald pipes). */
	public static final long EU_PER_ITEM = 1;
	/** Ticks between extraction attempts. */
	public static final int EXTRACT_INTERVAL = 10;
	/** Most items one extraction may pull (one stack). */
	public static final int MAX_EXTRACT = 64;
	/** Ticks until the next attempt when there was nothing to pull or no room for it. */
	private static final int IDLE_INTERVAL = 20;
	/** Ticks after which an item that could not go anywhere looks again. */
	private static final int WAIT_INTERVAL = 10;
	/** A pipe with this many stacks lets no more in. */
	public static final int MAX_ITEMS = 32;

	private final PipeType type;
	private final List<TravellingItem> items = new ArrayList<>();
	private final @Nullable EnergyBuffer energy;
	private final @Nullable PipeFilterContainer filter;
	private @Nullable Direction output;
	private int cooldown;
	private boolean needsSync;
	private boolean lastCarrying;
	private final PipeIntake[] intakes = new PipeIntake[6];
	/** Blocks this pipe has delivered to, by side: their ejectors must not push products back into the supply line. */
	private final @Nullable Block[] supplied = new Block[6];
	/** Sides of {@link #supplied} as loaded; the block is looked up when it is first needed. */
	private int suppliedSides;
	private final @Nullable PipeBlockEntity[] neighbors = new PipeBlockEntity[6];
	private int neighborsAt = -1;
	/** The last search of {@link PipeRoom} that came through here. */
	int visited;

	public PipeBlockEntity(BlockEntityType<?> blockEntityType, BlockPos pos, BlockState state) {
		super(blockEntityType, pos, state);
		this.type = ((ItemPipeBlock) state.getBlock()).type();
		this.energy = type.extracts()
			? new EnergyBuffer(64, EnergyTier.LV, EnergyTier.LV.packet(), EnergyTier.LV, 0, this,
				() -> level == null ? 0 : level.getGameTime(), this::setChanged)
			: null;
		this.filter = type.hasFilter() ? new PipeFilterContainer(this, type.filterSize()) : null;
	}

	@Override
	public boolean carrying() {
		return !items.isEmpty();
	}

	public PipeType type() {
		return type;
	}

	public List<TravellingItem> items() {
		return items;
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

	/** The storage other blocks insert into on {@code side}, or null where this pipe never touches blocks. */
	public @Nullable Storage<ItemVariant> intake(@Nullable Direction side) {
		if (side == null || !type.connectsToBlocks()) {
			return null;
		}
		int index = side.get3DDataValue();
		if (intakes[index] == null) {
			intakes[index] = new PipeIntake(this, side);
		}
		return intakes[index];
	}

	boolean takesFrom(Direction side) {
		if (!(level instanceof ServerLevel) || AbstractPipeBlock.closed(level, worldPosition, getBlockState())) {
			return false;
		}
		Block neighbor = level.getBlockState(worldPosition.relative(side)).getBlock();
		int index = side.get3DDataValue();
		if ((suppliedSides >> index & 1) != 0) {
			suppliedSides &= ~(1 << index);
			supplied[index] = neighbor;
		}
		if (neighbor != supplied[index]) {
			supplied[index] = null;
		}
		return neighbor != supplied[index] && !(neighbor instanceof AbstractPipeBlock);
	}

	private boolean connected(Direction direction) {
		return getBlockState().getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(direction));
	}

	@Override
	public void setLevel(Level level) {
		super.setLevel(level);
		if (!level.isClientSide()) {
			PipeRoom.topology++;
		}
	}

	@Override
	public void setRemoved() {
		super.setRemoved();
		if (level != null && !level.isClientSide()) {
			PipeRoom.topology++;
		}
	}

	/** The pipe on that side, if there is one in a loaded chunk. */
	@Nullable PipeBlockEntity neighbor(ServerLevel level, Direction side) {
		if (neighborsAt != PipeRoom.topology) {
			neighborsAt = PipeRoom.topology;
			for (Direction direction : Direction.values()) {
				BlockPos pos = worldPosition.relative(direction);
				neighbors[direction.get3DDataValue()] = level.isLoaded(pos) && level.getBlockEntity(pos) instanceof PipeBlockEntity pipe ? pipe : null;
			}
		}
		return neighbors[side.get3DDataValue()];
	}

	/** Whether such an item can leave through that side at all. */
	boolean leadsTo(Direction side, ItemVariant variant) {
		if (!connected(side) || type == PipeType.IRON && side != output) {
			return false;
		}
		if (type != PipeType.DIAMOND) {
			return true;
		}
		boolean empty = true;
		for (int i = 0; i < 9; i++) {
			ItemStack entry = filter.getItem(side.get3DDataValue() * 9 + i);
			if (variant.matches(entry)) {
				return true;
			}
			empty &= entry.isEmpty();
		}
		return empty;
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
		if (type.extracts() && --cooldown <= 0) {
			cooldown = EXTRACT_INTERVAL;
			extract(level);
		}
		if (type == PipeType.OBSIDIAN && level.getGameTime() % 5 == 0) {
			pickUp(level);
		}
		if (!items.isEmpty()) {
			for (TravellingItem item : List.copyOf(items)) {
				move(level, item);
			}
			setChanged();
		}
		if (needsSync) {
			needsSync = false;
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	private void move(ServerLevel level, TravellingItem item) {
		item.progress += item.speed;
		if (item.to == null && item.progress >= 0.5F) {
			boolean waiting = item.progress - item.speed >= 0.5F;
			item.progress = 0.5F;
			if (waiting && level.getGameTime() % WAIT_INTERVAL != 0) {
				item.progress += item.speed;
				return;
			}
			if (!waiting) {
				item.speed = type.speed().apply(item.speed);
				needsSync = true;
			}
			if (type == PipeType.VOID) {
				items.remove(item);
				needsSync = true;
				return;
			}
			item.to = route(level, item);
			if (item.to == null) {
				item.progress += item.speed;
				return;
			}
			needsSync = true;
		}
		if (item.to != null && item.progress >= 1.0F) {
			leave(level, item, item.to);
		}
	}

	/** Picks the side an item leaves through; back where it came from when no other side takes it; null = nowhere for now. */
	private @Nullable Direction route(ServerLevel level, TravellingItem item) {
		List<Direction> pipes = new ArrayList<>();
		List<Direction> inventories = new ArrayList<>();
		for (Direction direction : Direction.values()) {
			if (direction == item.from || !connected(direction)) {
				continue;
			}
			if (type == PipeType.IRON && direction != output) {
				continue;
			}
			BlockPos neighbor = worldPosition.relative(direction);
			if (level.getBlockEntity(neighbor) instanceof PipeBlockEntity) {
				if (!AbstractPipeBlock.closed(level, neighbor, level.getBlockState(neighbor))) {
					pipes.add(direction);
				}
			} else if (!type.extracts() && accepts(level, neighbor, direction, item.stack)) {
				inventories.add(direction);
			}
		}
		List<Direction> candidates = new ArrayList<>(type == PipeType.CLAY && !inventories.isEmpty() ? inventories : List.of());
		if (candidates.isEmpty()) {
			candidates.addAll(pipes);
			candidates.addAll(inventories);
		}
		if (type == PipeType.DIAMOND) {
			candidates = diamondFilter(candidates, item.stack);
		}
		if (candidates.isEmpty()) {
			// back into the pipe it came from, but never into a block: there it waits
			PipeBlockEntity back = item.from == null || !connected(item.from) ? null : neighbor(level, item.from);
			return back == null || AbstractPipeBlock.closed(level, back.worldPosition, back.getBlockState()) ? null : item.from;
		}
		return candidates.get(level.getRandom().nextInt(candidates.size()));
	}

	private static boolean accepts(ServerLevel level, BlockPos neighbor, Direction direction, ItemStack stack) {
		Storage<ItemVariant> storage = ItemStorage.SIDED.find(level, neighbor, direction.getOpposite());
		if (storage == null) {
			return false;
		}
		try (Transaction simulation = Transaction.openOuter()) {
			return storage.insert(ItemVariant.of(stack), stack.getCount(), simulation) > 0;
		}
	}

	/** Sides whose filter row lists the item; if none does, the sides with an empty row. */
	private List<Direction> diamondFilter(List<Direction> candidates, ItemStack stack) {
		List<Direction> matching = new ArrayList<>();
		List<Direction> open = new ArrayList<>();
		for (Direction direction : candidates) {
			boolean empty = true;
			boolean match = false;
			for (int i = 0; i < 9; i++) {
				ItemStack entry = filter.getItem(direction.get3DDataValue() * 9 + i);
				if (!entry.isEmpty()) {
					empty = false;
					match |= ItemStack.isSameItemSameComponents(entry, stack);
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

	private void leave(ServerLevel level, TravellingItem item, Direction direction) {
		items.remove(item);
		needsSync = true;
		BlockPos neighbor = worldPosition.relative(direction);
		if (level.getBlockEntity(neighbor) instanceof PipeBlockEntity next && connected(direction)
				&& !AbstractPipeBlock.closed(level, neighbor, next.getBlockState())) {
			next.receive(level, new TravellingItem(item.stack, direction.getOpposite(), null, item.progress - 1.0F, item.speed));
			return;
		}
		Storage<ItemVariant> storage = connected(direction) && !type.extracts()
			? ItemStorage.SIDED.find(level, neighbor, direction.getOpposite()) : null;
		if (storage != null) {
			long inserted;
			try (Transaction transaction = Transaction.openOuter()) {
				inserted = storage.insert(ItemVariant.of(item.stack), item.stack.getCount(), transaction);
				transaction.commit();
			}
			if (inserted > 0 && direction != item.from) {
				supplied[direction.get3DDataValue()] = level.getBlockState(neighbor).getBlock();
			}
			if (inserted >= item.stack.getCount()) {
				return;
			}
			item.stack.shrink((int) inserted);
		}
		// the target is full or gone: bounce back
		item.from = direction;
		item.to = null;
		item.progress = 0.0F;
		items.add(item);
	}

	/** Takes an item over; whoever lets items into the pipes has to ask {@link PipeRoom} first. */
	public void receive(ServerLevel level, TravellingItem item) {
		items.add(item);
		needsSync = true;
		setChanged();
	}

	private void extract(ServerLevel level) {
		if (energy == null || energy.stored() < EU_PER_ITEM || items.size() >= MAX_ITEMS) {
			return;
		}
		for (Direction direction : Direction.values()) {
			BlockPos neighbor = worldPosition.relative(direction);
			if (!connected(direction) || level.getBlockEntity(neighbor) instanceof PipeBlockEntity) {
				continue;
			}
			Storage<ItemVariant> storage = ItemStorage.SIDED.find(level, neighbor, direction.getOpposite());
			if (storage == null) {
				continue;
			}
			int max = (int) Math.min(MAX_EXTRACT, energy.stored() / EU_PER_ITEM);
			for (StorageView<ItemVariant> view : storage.nonEmptyViews()) {
				ItemVariant variant = view.getResource();
				if (!passesEmeraldFilter(variant)) {
					continue;
				}
				long room = PipeRoom.find(level, this, direction, variant, Math.min(max, variant.getItem().getDefaultMaxStackSize()), null);
				if (room == 0) {
					continue;
				}
				long extracted;
				try (Transaction transaction = Transaction.openOuter()) {
					extracted = storage.extract(variant, room, transaction);
					transaction.commit();
				}
				if (extracted > 0) {
					energy.consume(extracted * EU_PER_ITEM);
					receive(level, new TravellingItem(variant.toStack((int) extracted), direction, null, 0.0F, PipeType.EXTRACT_SPEED));
					return;
				}
			}
		}
		cooldown = IDLE_INTERVAL;
	}

	/** Emerald pipes only extract what their filter lists (an empty filter lets everything through). */
	private boolean passesEmeraldFilter(ItemVariant variant) {
		if (type != PipeType.EMERALD || filter.isEmpty()) {
			return true;
		}
		for (int i = 0; i < filter.getContainerSize(); i++) {
			ItemStack entry = filter.getItem(i);
			if (!entry.isEmpty() && variant.matches(entry)) {
				return true;
			}
		}
		return false;
	}

	/** Obsidian pipes swallow dropped items in the block space around them. */
	private void pickUp(ServerLevel level) {
		AABB area = new AABB(worldPosition).inflate(1.0);
		for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, area, ItemEntity::isAlive)) {
			if (items.size() >= MAX_ITEMS) {
				return;
			}
			Vec3 offset = entity.position().subtract(Vec3.atCenterOf(worldPosition));
			Direction side = Direction.getApproximateNearest(offset.x, offset.y, offset.z);
			boolean open = !connected(side);
			ItemStack stack = entity.getItem();
			int room = (int) PipeRoom.find(level, this, null, ItemVariant.of(stack), stack.getCount(), null);
			if (room > 0) {
				receive(level, new TravellingItem(stack.copyWithCount(room), open ? side : null, null, open ? 0.0F : 0.5F, PipeType.EXTRACT_SPEED));
				if (room == stack.getCount()) {
					entity.discard();
				} else {
					entity.setItem(stack.copyWithCount(stack.getCount() - room));
				}
			}
		}
	}

	/** Iron pipes: turn the output to the next connected side. */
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
		needsSync = true;
		setChanged();
	}

	// --- Client -------------------------------------------------------------------------------------------------

	public void clientTick() {
		for (TravellingItem item : items) {
			item.progress = Math.min(item.progress + item.speed, item.to == null ? 0.5F : 1.0F);
		}
	}

	// --- Menu (diamond and emerald filters) ---------------------------------------------------------------------

	@Override
	public Component getDisplayName() {
		return Component.translatable(getBlockState().getBlock().getDescriptionId());
	}

	@Override
	public @Nullable AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
		if (filter == null) {
			return null;
		}
		return FilterMenu.open(containerId, inventory, filter);
	}

	// --- Settings card ------------------------------------------------------------------------------------------

	@Override
	public String settingsKind() {
		return "item_pipe." + type.id();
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
		items.clear();
		input.listOrEmpty("items", TravellingItem.CODEC).stream().forEach(items::add);
		suppliedSides = input.getIntOr("supplied", 0);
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
		ValueOutput.TypedOutputList<TravellingItem> list = output.list("items", TravellingItem.CODEC);
		for (TravellingItem item : items) {
			if (!item.stack.isEmpty()) {
				list.add(item);
			}
		}
		int sides = suppliedSides;
		for (int i = 0; i < supplied.length; i++) {
			sides |= supplied[i] == null ? 0 : 1 << i;
		}
		output.putInt("supplied", sides);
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
		if (level != null) {
			for (TravellingItem item : items) {
				Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, item.stack);
			}
			items.clear();
			if (filter != null) {
				filter.dropOwed(level, pos);
			}
		}
	}
}

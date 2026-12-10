package dev.hemicraft.machine;

import dev.hemicraft.api.redstone.ControlChannel;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ContainerStorage;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import dev.hemicraft.api.energy.EnergyApi;
import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.api.redstone.BundledApi;
import dev.hemicraft.energy.EnergyEffects;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CookingFuel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;
import org.jspecify.annotations.Nullable;
import team.reborn.energy.api.EnergyStorage;

/**
 * Base of every block with an inventory and an EU buffer (generators, storage, transformers, later the processing
 * machines). Handles saving, the screen, item automation through {@link WorldlyContainer}, and exposes the buffer
 * to our energy net and to Team Reborn Energy on the faces the subclass allows.
 */
public abstract class MachineBlockEntity extends BaseContainerBlockEntity implements WorldlyContainer, Configurable, ControlChannel {
	protected final EnergyBuffer energy;
	private int bundledMask;
	protected NonNullList<ItemStack> items;
	private final int[] allSlots;
	private boolean energyChanged;
	/** Work or burn progress, 0–1000, shown on the screen. */
	protected int progress;
	/** Machine-specific screen number (tenths of EU/t for generators). */
	protected int rate;
	/** Machine-specific mode shown on the screen (the redstone mode of processing machines). */
	protected int mode;
	/** Menu button id that cycles the redstone mode. */
	public static final int BUTTON_REDSTONE = 0;
	/** First of twelve menu buttons that change a side: six forwards, six backwards. */
	public static final int BUTTON_SIDES = 100;
	private int sides;
	/** The control channel this machine listens to, or -1 for any signal (ADR-0066). */
	private int controlChannel = -1;
	private long overvoltageUntil;
	/** How often ejector and pulling upgrades move items, in ticks. */
	private static final int TRANSFER_INTERVAL = 10;
	private final long baseCapacity;
	private final EnergyTier baseInputTier;
	private final long baseMaxInput;
	private @Nullable int[] upgradeSlots;
	private Upgrades upgrades = Upgrades.NONE;
	private boolean upgradesDirty = true;

	private final ContainerData data = new ContainerData() {
		@Override
		public int get(int index) {
			return switch (index) {
				case MachineData.STORED_LO -> MachineData.lo(energy.stored());
				case MachineData.STORED_HI -> MachineData.hi(energy.stored());
				case MachineData.CAPACITY_LO -> MachineData.lo(energy.capacity());
				case MachineData.CAPACITY_HI -> MachineData.hi(energy.capacity());
				case MachineData.PROGRESS -> progress;
				case MachineData.RATE -> MachineData.lo(rate);
				case MachineData.RATE_HI -> MachineData.hi(rate);
				case MachineData.MODE -> mode;
				case MachineData.SIDES -> sides;
				case MachineData.OVERVOLTAGE -> overvoltage() ? energy.inputTier().ordinal() + 1 : 0;
				default -> 0;
			};
		}

		@Override
		public void set(int index, int value) {
			// server side values are never set from the client
		}

		@Override
		public int getCount() {
			return MachineData.COUNT;
		}
	};

	protected MachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, long capacity, EnergyTier inputTier,
			long maxInput, EnergyTier outputTier, long maxOutput) {
		super(type, pos, state);
		this.baseCapacity = capacity;
		this.baseInputTier = inputTier;
		this.baseMaxInput = maxInput;
		this.items = NonNullList.withSize(layout().size(), ItemStack.EMPTY);
		this.allSlots = IntStream.range(0, items.size()).toArray();
		this.energy = new EnergyBuffer(capacity, inputTier, maxInput, outputTier, maxOutput, this,
			() -> level == null ? 0 : level.getGameTime(), () -> energyChanged = true);
		this.energy.onOvervoltage(packet -> {
			overvoltageUntil = level.getGameTime() + 10;
			EnergyEffects.overvoltage(level, worldPosition);
		});
	}

	/** Slot layout of this machine's screen; must not depend on instance fields (called from the constructor). */
	public abstract MachineLayout layout();

	protected abstract MenuType<MachineMenu> menuType();

	/** Called every server tick. */
	protected abstract void tick(ServerLevel level);

	/** Whether the net may push energy in on {@code side}. */
	protected boolean inputFace(Direction side) {
		return energy.maxInput() > 0;
	}

	/** Whether the net may draw energy out on {@code side}. */
	protected boolean outputFace(Direction side) {
		return false;
	}

	/** Whether a broken block keeps its energy on the dropped item (storage blocks). */
	protected boolean keepsEnergy() {
		return false;
	}

	/** Which items an {@link MachineLayout.SlotKind#INPUT} slot accepts. */
	protected boolean acceptsInput(int slot, ItemStack stack) {
		return true;
	}

	/** Which items pipes, hoppers and upgrades may put into an input slot; stricter than what a player may. */
	protected boolean acceptsAutomated(int slot, ItemStack stack) {
		return true;
	}

	/** Which items a {@link MachineLayout.SlotKind#FUEL} slot accepts; default: furnace fuel. */
	protected boolean isFuel(ItemStack stack) {
		return stack.has(DataComponents.COOKING_FUEL);
	}

	/** Furnace burn time of {@code stack} in ticks (0 = not a fuel). */
	protected int furnaceBurnTime(ServerLevel level, ItemStack stack) {
		return ResolvableInt.getFromItem(stack, DataComponents.COOKING_FUEL, CookingFuel::burnTime, getLootContext(level), 0);
	}

	/** Called after loading the items and before loading the energy (upgrades may change the capacity). */
	protected void onItemsLoaded() {
	}

	/** Shows the working texture on blocks with an {@code active} property. */
	protected void setActive(ServerLevel level, boolean active) {
		BlockState state = getBlockState();
		if (state.hasProperty(HorizontalMachineBlock.ACTIVE) && state.getValue(HorizontalMachineBlock.ACTIVE) != active) {
			level.setBlock(worldPosition, state.setValue(HorizontalMachineBlock.ACTIVE, active), Block.UPDATE_ALL);
		}
	}

	public final void serverTick(ServerLevel level) {
		if (upgradesDirty) {
			applyUpgrades();
		}
		if (upgradeSlots().length > 0 && level.getGameTime() % TRANSFER_INTERVAL == Math.floorMod(worldPosition.hashCode(), TRANSFER_INTERVAL)) {
			if (upgrades.pulling()) {
				forNeighbors(level, (neighbor, direction) -> StorageUtil.move(neighbor, ContainerStorage.of(this, direction), variant -> true, 64, null));
			}
			if (upgrades.ejector()) {
				forNeighbors(level, (neighbor, direction) -> StorageUtil.move(ContainerStorage.of(this, direction), neighbor, variant -> true, 64, null));
			}
		}
		tick(level);
		int bundled = bundledOutput();
		if (bundled != bundledMask) {
			bundledMask = bundled;
			level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
		}
		if (energyChanged) {
			energyChanged = false;
			super.setChanged();
		}
	}

	/** Called when the slots may have changed, but not when only the stored energy did. */
	protected void onContentsChanged() {
	}

	@Override
	public void setChanged() {
		super.setChanged();
		upgradesDirty = true;
		onContentsChanged();
	}

	/** Slots that take upgrades (IC2 standard, ADR-0064): by default those of the layout's upgrade kind. */
	protected int[] upgradeSlots() {
		if (upgradeSlots == null) {
			upgradeSlots = IntStream.range(0, layout().size()).filter(i -> layout().slots().get(i).kind() == MachineLayout.SlotKind.UPGRADE).toArray();
		}
		return upgradeSlots;
	}

	/** The upgrades in the machine's upgrade slots. */
	public Upgrades upgrades() {
		return upgrades;
	}

	/** Call when an upgrade slot may have changed without {@link #setChanged()}. */
	protected void upgradesChanged() {
		upgradesDirty = true;
	}

	/** Transformer upgrades raise the input tier, storage upgrades the capacity. */
	private void applyUpgrades() {
		upgradesDirty = false;
		if (upgradeSlots().length == 0) {
			return;
		}
		List<ItemStack> stacks = new ArrayList<>();
		for (int slot : upgradeSlots()) {
			stacks.add(getItem(slot));
		}
		Upgrades updated = Upgrades.of(stacks);
		EnergyTier[] tiers = EnergyTier.values();
		EnergyTier tier = tiers[Math.min(tiers.length - 1, baseInputTier.ordinal() + updated.transformers())];
		long maxInput = updated.transformers() > 0 ? tier.packet() : baseMaxInput;
		// The buffer must hold at least one packet, or a transformer-upgraded machine could never fill up.
		long capacity = Math.max(baseCapacity, tier.packet()) + updated.storage() * Upgrades.STORAGE_PER_UPGRADE;
		if (updated.equals(upgrades) && energy.capacity() == capacity) {
			return;
		}
		upgrades = updated;
		energy.setRates(tier, maxInput, energy.outputTier(), energy.maxOutput());
		energy.setCapacity(capacity);
		if (level != null) {
			dev.hemicraft.energy.net.EnergyNets.markDirty(level);
		}
	}

	private void forNeighbors(ServerLevel level, BiConsumer<Storage<ItemVariant>, Direction> action) {
		for (BlockPos door : doors()) {
			for (Direction direction : Direction.values()) {
				BlockPos pos = door.relative(direction);
				Storage<ItemVariant> neighbor = inside(pos) ? null : ItemStorage.SIDED.find(level, pos, direction.getOpposite());
				if (neighbor != null) {
					action.accept(neighbor, direction);
				}
			}
		}
	}

	/** Blocks through which ejector and pulling upgrades reach the neighbours. */
	protected Iterable<BlockPos> doors() {
		return List.of(worldPosition);
	}

	/** Whether {@code pos} belongs to the machine itself. */
	protected boolean inside(BlockPos pos) {
		return false;
	}

	/**
	 * Bundled channels this block sends to cables against it (ADR-0016), as a bit mask: by default white while the
	 * machine works.
	 */
	protected int bundledOutput() {
		BlockState state = getBlockState();
		return state.hasProperty(HorizontalMachineBlock.ACTIVE) && state.getValue(HorizontalMachineBlock.ACTIVE) ? 1 : 0;
	}

	/** The bundled channels last sent (updated every server tick). */
	public int bundledMask() {
		return bundledMask;
	}

	/** Generation rate in tenths of EU/t, or the transformer mode (1 = step up); shown on screens and in Jade. */
	public int rate() {
		return rate;
	}

	/** Whether the machine has just refused energy because of its voltage. */
	public boolean overvoltage() {
		return level != null && level.getGameTime() < overvoltageUntil;
	}

	public int sides() {
		return sides;
	}

	public void setSides(int sides) {
		this.sides = sides;
		setChanged();
	}

	void cycleSide(int button) {
		MachineSides.Side side = MachineSides.Side.values()[button % 6];
		MachineSides.Mode[] modes = MachineSides.Mode.values();
		int mode = MachineSides.get(sides, side).ordinal() + (button < 6 ? 1 : modes.length - 1);
		setSides(MachineSides.set(sides, side, modes[mode % modes.length]));
	}

	/** Whether items may leave through {@code side}. */
	public boolean gives(Direction side) {
		return sideMode(side).out();
	}

	private MachineSides.Mode sideMode(@Nullable Direction side) {
		return side == null ? MachineSides.Mode.BOTH : MachineSides.get(sides, MachineSides.Side.of(getBlockState(), side));
	}

	/** Handles a menu button press on the server; returns whether anything changed. */
	public boolean onButton(Player player, int id) {
		return false;
	}

	public EnergyBuffer energy() {
		return energy;
	}

	public int comparatorLevel() {
		return energy.comparatorLevel();
	}

	/** Registers the energy lookups (our net and Team Reborn) for one block entity type. */
	public static <T extends MachineBlockEntity> void registerEnergy(BlockEntityType<T> type) {
		EnergyApi.SINK.registerForBlockEntity((be, side) -> side != null && be.inputFace(side) ? be.energy.sink : null, type);
		EnergyApi.SOURCE.registerForBlockEntity((be, side) -> side != null && be.outputFace(side) ? be.energy.source : null, type);
		EnergyStorage.SIDED.registerForBlockEntity((be, side) -> ((MachineBlockEntity) be).trStorage(side), type);
		BundledApi.EMITTER.registerForBlockEntity((be, side) -> channel -> (be.bundledMask() >> channel & 1) != 0 ? 255 : 0, type);
	}

	private @Nullable EnergyStorage trStorage(@Nullable Direction side) {
		if (side == null) {
			return energy.trStorage(false, false);
		}
		boolean in = inputFace(side);
		boolean out = outputFace(side);
		return in || out ? energy.trStorage(in, out) : null;
	}

	// --- Settings card ------------------------------------------------------------------------------------------

	@Override
	public String settingsKind() {
		return "machine";
	}

	@Override
	public void saveSettings(ValueOutput output) {
		if (layout().sides()) {
			output.putInt("sides", sides);
		}
		output.putInt("control_channel", controlChannel);
	}

	@Override
	public void loadSettings(ValueInput input) {
		if (layout().sides()) {
			input.getInt("sides").ifPresent(this::setSides);
		}
		input.getInt("control_channel").ifPresent(this::setControlChannel);
	}

	// --- Persistence --------------------------------------------------------------------------------------------

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		items = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
		ContainerHelper.loadAllItems(input, items);
		applyUpgrades();
		onItemsLoaded();
		energy.load(input);
		progress = input.getIntOr("progress", 0);
		sides = input.getIntOr("sides", 0);
		controlChannel = input.getIntOr("control_channel", -1);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		ContainerHelper.saveAllItems(output, items);
		energy.save(output);
		output.putInt("progress", progress);
		output.putInt("sides", sides);
		output.putInt("control_channel", controlChannel);
	}

	@Override
	public int controlChannel() {
		return controlChannel;
	}

	public void setControlChannel(int channel) {
		controlChannel = channel < 0 || channel >= BundledApi.CHANNELS ? -1 : channel;
		setChanged();
	}

	@Override
	protected void collectImplicitComponents(DataComponentMap.Builder components) {
		super.collectImplicitComponents(components);
		if (keepsEnergy() && energy.stored() > 0) {
			components.set(EnergyStorage.ENERGY_COMPONENT, energy.stored());
		}
	}

	@Override
	protected void applyImplicitComponents(DataComponentGetter components) {
		super.applyImplicitComponents(components);
		if (keepsEnergy()) {
			Long stored = components.get(EnergyStorage.ENERGY_COMPONENT);
			energy.setStored(stored == null ? 0 : stored);
		}
	}

	@Override
	public void removeComponentsFromTag(ValueOutput output) {
		super.removeComponentsFromTag(output);
		output.discard("energy");
	}

	// --- Container ----------------------------------------------------------------------------------------------

	@Override
	protected Component getDefaultName() {
		return Component.translatable(getBlockState().getBlock().getDescriptionId());
	}

	@Override
	protected NonNullList<ItemStack> getItems() {
		return items;
	}

	@Override
	protected void setItems(NonNullList<ItemStack> items) {
		this.items = items;
	}

	@Override
	public int getContainerSize() {
		return items.size();
	}

	@Override
	protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
		return new MachineMenu(menuType(), containerId, inventory, this, data, layout());
	}

	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		return switch (layout().slots().get(slot).kind()) {
			case INPUT -> acceptsInput(slot, stack);
			case OUTPUT -> false;
			case CHARGE, DISCHARGE -> ItemEnergy.isEnergyItem(stack);
			case FUEL -> isFuel(stack);
			case UPGRADE -> stack.getItem() instanceof UpgradeItem;
		};
	}

	@Override
	public int[] getSlotsForFace(Direction side) {
		return allSlots;
	}

	@Override
	public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
		return sideMode(side).in() && switch (layout().slots().get(slot).kind()) {
			case UPGRADE -> false;
			case INPUT -> canPlaceItem(slot, stack) && acceptsAutomated(slot, stack);
			default -> canPlaceItem(slot, stack);
		};
	}

	@Override
	public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
		return sideMode(side).out() && switch (layout().slots().get(slot).kind()) {
			case OUTPUT -> true;
			case CHARGE -> ItemEnergy.isFull(stack);
			case DISCHARGE -> ItemEnergy.isDrained(stack);
			case FUEL -> !isFuel(stack); // the empty bucket
			default -> false;
		};
	}
}

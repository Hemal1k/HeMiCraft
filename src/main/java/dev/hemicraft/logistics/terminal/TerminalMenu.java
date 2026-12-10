package dev.hemicraft.logistics.terminal;

import dev.hemicraft.logistics.terminal.TerminalPackets.Craftable;
import java.util.Set;
import java.util.HashSet;
import dev.hemicraft.logistics.terminal.TerminalPackets.Action;
import dev.hemicraft.logistics.terminal.TerminalPackets.Contents;
import dev.hemicraft.redstone.bench.PatternMenu;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Crafting grid, result and player inventory are ordinary slots; the stored items are sent as a list of amounts. */
public final class TerminalMenu extends PatternMenu {
	public static final int COLUMNS = 13;
	public static final int ROWS = 6;
	public static final int LIST_Y = 20;
	public static final int INVENTORY_Y = LIST_Y + ROWS * 18 + 14;
	public static final int GRID_X = 189;
	public static final int GRID_Y = LIST_Y + ROWS * 18 + 5;
	public static final int PLAYER_START = RESULT + 1;
	public static final int PLAYER_END = PLAYER_START + 36;
	private static final int INTERVAL = 10;
	private static final int MOST_PER_PACKET = 256;

	private final @Nullable TerminalBlockEntity terminal;
	/** The wireless terminal it was opened with, which pays while it is open. */
	private final @Nullable ItemStack wireless;
	private int ticks;
	private @Nullable TerminalNetwork network;
	private long networkAt = -1;
	private int untilUpdate;
	private int craftedAtOnce;
	/** What the player has been told. On the client: what is stored. */
	public final Map<ItemVariant, Long> contents = new HashMap<>();
	/** On the client: how many chests and crates there are, -1 until it is known. */
	public int stores = -1;
	/** What the crafters can make; on the server, what the player has been told. */
	public final Set<ItemVariant> craftable = new HashSet<>();
	/** Crafts still queued at the terminal. */
	public int jobs;
	/** On the client: changes with {@link #contents}. */
	public int version;

	public TerminalMenu(int containerId, Inventory inventory) {
		this(containerId, inventory, new SimpleContainer(GRID), null, null);
	}

	TerminalMenu(int containerId, Inventory inventory, TerminalBlockEntity terminal) {
		this(containerId, inventory, terminal.grid, terminal, null);
	}

	TerminalMenu(int containerId, Inventory inventory, TerminalBlockEntity terminal, ItemStack wireless) {
		this(containerId, inventory, terminal.grid, terminal, wireless);
	}

	private TerminalMenu(int containerId, Inventory inventory, Container grid, @Nullable TerminalBlockEntity terminal, @Nullable ItemStack wireless) {
		super(TerminalContent.TERMINAL_MENU, containerId, inventory, grid);
		this.terminal = terminal;
		this.wireless = wireless;
		addGrid(GRID_X, GRID_Y, GRID_X + 18, GRID_Y + 63);
		addStandardInventorySlots(inventory, 8, INVENTORY_Y);
	}

	@Nullable TerminalNetwork network() {
		if (terminal != null && terminal.getLevel() instanceof ServerLevel level && (network == null || networkAt != level.getGameTime())) {
			network = new TerminalNetwork(level, terminal);
			networkAt = level.getGameTime();
		}
		return network;
	}

	@Override
	public void broadcastChanges() {
		super.broadcastChanges();
		if (wireless != null && player instanceof ServerPlayer && ++ticks % 20 == 0) {
			WirelessTerminalItem item = (WirelessTerminalItem) wireless.getItem();
			if (!item.use(wireless, player, WirelessTerminalItem.COST_PER_SECOND)) {
				item.setStoredEnergy(wireless, 0);
			}
		}
		if (player instanceof ServerPlayer viewer && --untilUpdate <= 0) {
			untilUpdate = INTERVAL;
			update(viewer);
		}
	}

	private void update(ServerPlayer viewer) {
		TerminalNetwork found = network();
		if (found == null) {
			return;
		}
		Map<ItemVariant, Long> now = found.contents();
		Map<ItemVariant, Long> changes = new HashMap<>();
		now.forEach((variant, amount) -> {
			if (!amount.equals(contents.get(variant))) {
				changes.put(variant, amount);
			}
		});
		contents.keySet().forEach(variant -> {
			if (!now.containsKey(variant)) {
				changes.put(variant, 0L);
			}
		});
		Set<ItemVariant> canMake = found.craftable();
		int queued = terminal == null ? 0 : terminal.jobs();
		if (!canMake.equals(craftable) || queued != jobs) {
			craftable.clear();
			craftable.addAll(canMake);
			jobs = queued;
			ServerPlayNetworking.send(viewer, new Craftable(containerId, jobs, List.copyOf(craftable)));
		}
		if (changes.isEmpty() && stores == found.size()) {
			return;
		}
		contents.clear();
		contents.putAll(now);
		stores = found.size();
		Map<ItemVariant, Long> part = new HashMap<>();
		for (Map.Entry<ItemVariant, Long> change : changes.entrySet()) {
			part.put(change.getKey(), change.getValue());
			if (part.size() == MOST_PER_PACKET) {
				ServerPlayNetworking.send(viewer, new Contents(containerId, stores, part));
				part = new HashMap<>();
			}
		}
		ServerPlayNetworking.send(viewer, new Contents(containerId, stores, part));
	}

	/** On the client. */
	public void receive(Contents news) {
		stores = news.stores();
		news.amounts().forEach((variant, amount) -> {
			if (amount == 0) {
				contents.remove(variant);
			} else {
				contents.put(variant, amount);
			}
		});
		version++;
	}

	/** On the client. */
	public void receive(Craftable news) {
		craftable.clear();
		craftable.addAll(news.items());
		jobs = news.jobs();
		version++;
	}

	public void act(Action action, ItemVariant variant) {
		TerminalNetwork found = network();
		if (found == null) {
			return;
		}
		untilUpdate = 0;
		ItemStack carried = getCarried();
		switch (action) {
			case TAKE_STACK, TAKE_HALF -> {
				if (carried.isEmpty() && !variant.isBlank()) {
					int most = (int) Math.min(variant.toStack().getMaxStackSize(), found.contents().getOrDefault(variant, 0L));
					int taken = found.take(variant, action == Action.TAKE_HALF ? (most + 1) / 2 : most);
					setCarried(taken == 0 ? ItemStack.EMPTY : variant.toStack(taken));
				}
			}
			case MOVE_STACK -> {
				int taken = variant.isBlank() ? 0 : found.take(variant, variant.toStack().getMaxStackSize());
				if (taken > 0) {
					ItemStack stack = variant.toStack(taken);
					moveItemStackTo(stack, PLAYER_START, PLAYER_END, true);
					giveBack(putAway(stack));
				}
			}
			case PUT_ALL, PUT_ONE -> {
				if (!carried.isEmpty()) {
					carried.shrink(found.put(ItemVariant.of(carried), action == Action.PUT_ONE ? 1 : carried.getCount()));
					setCarried(carried);
				}
			}
			case CLEAR_GRID -> clearGrid();
			case CRAFT_ONE, CRAFT_STACK -> {
				if (terminal != null && !variant.isBlank()) {
					terminal.request(player, found, variant, action == Action.CRAFT_ONE ? 1 : variant.toStack().getMaxStackSize());
				}
			}
		}
	}

	private void clearGrid() {
		for (int slot = 0; slot < GRID; slot++) {
			giveBack(putAway(grid.removeItemNoUpdate(slot)));
		}
		grid.setChanged();
	}

	private void giveBack(ItemStack stack) {
		if (!stack.isEmpty()) {
			player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
		}
	}

	/** Takes the items from the network, or else from the player. */
	public void layOut(List<ItemVariant> pattern) {
		TerminalNetwork found = network();
		if (found == null) {
			return;
		}
		clearGrid();
		untilUpdate = 0;
		for (int slot = 0; slot < Math.min(GRID, pattern.size()); slot++) {
			ItemVariant variant = pattern.get(slot);
			if (!variant.isBlank() && (found.take(variant, 1) == 1 || takeFromPlayer(variant))) {
				grid.setItem(slot, variant.toStack());
			}
		}
	}

	private boolean takeFromPlayer(ItemVariant variant) {
		for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
			if (variant.matches(stack)) {
				stack.shrink(1);
				return true;
			}
		}
		return false;
	}

	@Override
	protected boolean useSpare(ItemStack pattern) {
		TerminalNetwork found = network();
		untilUpdate = 0;
		return found != null && found.take(ItemVariant.of(pattern), 1) == 1;
	}

	@Override
	protected ItemStack putAway(ItemStack stack) {
		TerminalNetwork found = network();
		if (found != null && !stack.isEmpty()) {
			stack.shrink(found.put(ItemVariant.of(stack), stack.getCount()));
		}
		return stack;
	}

	@Override
	public void clicked(int slot, int button, ContainerInput input, Player player) {
		craftedAtOnce = 0;
		super.clicked(slot, button, input, player);
	}

	/** The server puts items away; the result is crafted until there is a stack of it. */
	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		ItemStack stack = slot.getItem();
		if (stack.isEmpty()) {
			return ItemStack.EMPTY;
		}
		if (index == RESULT) {
			craftedAtOnce += stack.getCount();
			return craftedAtOnce > stack.getMaxStackSize() ? ItemStack.EMPTY : quickMoveResult(PLAYER_START, PLAYER_END);
		}
		if (!player.level().isClientSide()) {
			slot.setByPlayer(putAway(stack.copy()));
			untilUpdate = 0;
		}
		return ItemStack.EMPTY;
	}

	@Override
	public boolean stillValid(Player player) {
		if (terminal == null) {
			return true;
		}
		if (wireless == null) {
			return Container.stillValidBlockEntity(terminal, player);
		}
		// as long as the player keeps the item, it has charge and the terminal is in reach
		return !terminal.isRemoved() && player.level() instanceof ServerLevel level && WirelessTerminalItem.terminal(level, player, wireless) == terminal
			&& player.getInventory().contains(stack -> stack == wireless) && (player.getAbilities().instabuild || ((WirelessTerminalItem) wireless.getItem()).getStoredEnergy(wireless) > 0);
	}
}

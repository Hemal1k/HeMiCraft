package dev.hemicraft.logistics.pipe;

import dev.hemicraft.HeMiCraft;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** The filter of a pipe. Clicking a slot with an item shows the item there and keeps it in the hand. */
public final class FilterMenu extends AbstractContainerMenu {
	/** Diamond pipes: one row for each side. */
	public static final MenuType<FilterMenu> SORTING = register("sorting_filter", 6);
	public static final MenuType<FilterMenu> PLAIN = register("filter", 3);

	/** Client to server: an item was dragged from a recipe viewer into a slot. */
	public record SetPayload(int menu, int slot, ItemStack stack) implements CustomPacketPayload {
		public static final Type<SetPayload> TYPE = new Type<>(HeMiCraft.id("set_filter"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SetPayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, SetPayload::menu,
			ByteBufCodecs.VAR_INT, SetPayload::slot, ItemStack.OPTIONAL_STREAM_CODEC, SetPayload::stack, SetPayload::new);

		@Override
		public Type<SetPayload> type() {
			return TYPE;
		}
	}

	private final Container filter;
	private final int rows;

	private FilterMenu(MenuType<FilterMenu> type, int containerId, Inventory inventory, Container filter, int rows) {
		super(type, containerId);
		checkContainerSize(filter, rows * 9);
		this.filter = filter;
		this.rows = rows;
		for (int i = 0; i < rows * 9; i++) {
			addSlot(new Slot(filter, i, left() + i % 9 * 18, 18 + i / 9 * 18, Slot.Section.CONTAINER) {
				@Override
				public boolean mayPlace(ItemStack stack) {
					return false;
				}

				@Override
				public boolean mayPickup(Player player) {
					return false;
				}
			});
		}
		addStandardInventorySlots(inventory, left(), inventoryY());
	}

	private static MenuType<FilterMenu> register(String name, int rows) {
		return Registry.register(BuiltInRegistries.MENU, HeMiCraft.id(name), new MenuType<>((id, inventory) ->
			new FilterMenu(rows == 6 ? FilterMenu.SORTING : FilterMenu.PLAIN, id, inventory, new SimpleContainer(rows * 9), rows), FeatureFlags.VANILLA_SET));
	}

	static FilterMenu open(int containerId, Inventory inventory, PipeFilterContainer filter) {
		filter.giveBack(inventory.player);
		int rows = filter.getContainerSize() / 9;
		return new FilterMenu(rows == 6 ? SORTING : PLAIN, containerId, inventory, filter, rows);
	}

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(SetPayload.TYPE, SetPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(SetPayload.TYPE, (payload, context) -> {
			if (context.player().containerMenu instanceof FilterMenu menu && menu.containerId == payload.menu() && menu.stillValid(context.player())) {
				menu.set(payload.slot(), payload.stack());
			}
		});
	}

	public boolean sorting() {
		return rows == 6;
	}

	/** Left edge of the slots; sorting filters have a column for the sides in front of them. */
	public int left() {
		return sorting() ? 28 : 8;
	}

	public int inventoryY() {
		return 18 + rows * 18 + 14;
	}

	public int size() {
		return rows * 9;
	}

	public void set(int slot, ItemStack stack) {
		if (slot >= 0 && slot < size()) {
			filter.setItem(slot, stack.copyWithCount(1));
		}
	}

	@Override
	public void clicked(int slot, int button, ContainerInput input, Player player) {
		if (slot < 0 || slot >= size()) {
			super.clicked(slot, button, input, player);
		} else if (input == ContainerInput.PICKUP || input == ContainerInput.QUICK_MOVE) {
			set(slot, input == ContainerInput.PICKUP ? getCarried() : ItemStack.EMPTY);
		} else if (input == ContainerInput.SWAP) {
			set(slot, player.getInventory().getItem(button));
		}
	}

	/** Shows the item in the first free slot. */
	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		ItemStack stack = slots.get(index).getItem();
		for (int i = 0; i < size() && !stack.isEmpty(); i++) {
			if (ItemStack.isSameItemSameComponents(filter.getItem(i), stack)) {
				break;
			}
			if (filter.getItem(i).isEmpty()) {
				set(i, stack);
				break;
			}
		}
		return ItemStack.EMPTY;
	}

	@Override
	public boolean canTakeItemForPickAll(ItemStack carried, Slot target) {
		return target.container != filter;
	}

	@Override
	public boolean stillValid(Player player) {
		return filter.stillValid(player);
	}
}

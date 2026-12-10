package dev.hemicraft.energy.monitor;

import dev.hemicraft.energy.EnergyContent;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Has no slots; sends a new {@link EnergyReading} every second while it is open. */
public final class EnergyMonitorMenu extends AbstractContainerMenu {
	private static final int INTERVAL = 20;
	private final @Nullable EnergyMonitorBlockEntity monitor;
	private final @Nullable Player player;
	private int ticks;
	/** On the client: what to show. */
	public EnergyReading reading;

	public EnergyMonitorMenu(int containerId, Inventory inventory) {
		this(containerId, null, null);
	}

	EnergyMonitorMenu(int containerId, @Nullable EnergyMonitorBlockEntity monitor, @Nullable Player player) {
		super(EnergyContent.ENERGY_MONITOR_MENU, containerId);
		this.monitor = monitor;
		this.player = player;
		reading = new EnergyReading(containerId, true, 0, 0, new int[0], new int[0]);
	}

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(EnergyReading.TYPE, EnergyReading.CODEC);
	}

	@Override
	public void broadcastChanges() {
		super.broadcastChanges();
		if (monitor != null && player instanceof ServerPlayer viewer && ticks++ % INTERVAL == 0) {
			ServerPlayNetworking.send(viewer, monitor.reading(containerId));
		}
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		return ItemStack.EMPTY;
	}

	@Override
	public boolean stillValid(Player player) {
		return monitor == null || Container.stillValidBlockEntity(monitor, player);
	}
}

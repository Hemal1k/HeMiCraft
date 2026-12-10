package dev.hemicraft.client.map;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hemicraft.HeMiCraft;
import dev.hemicraft.client.ClientConfig;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

/** Minimap, world map and waypoints (ADR-0041): client only, works on every server. */
public final class ClientMap {
	private static final int SAVE_INTERVAL = 600;
	private static final MapScanner SCANNER = new MapScanner();
	private static @Nullable MapStore store;
	private static @Nullable Waypoints waypoints;
	private static @Nullable MachineMarks machines;
	private static @Nullable ClientLevel level;
	private static @Nullable BlockPos lastCaveScan;
	private static boolean underground;
	private static boolean dead;
	private static int roofTicks;

	private ClientMap() {
	}

	public static void init() {
		KeyMapping.Category category = KeyMapping.Category.register(HeMiCraft.id("map"));
		KeyMapping open = key(MapText.KEY_MAP, InputConstants.KEY_M, category);
		KeyMapping mark = key(MapText.KEY_WAYPOINT, InputConstants.KEY_N, category);
		KeyMapping zoomIn = key(MapText.KEY_ZOOM_IN, InputConstants.KEY_RBRACKET, category);
		KeyMapping zoomOut = key(MapText.KEY_ZOOM_OUT, InputConstants.KEY_LBRACKET, category);
		KeyMapping toggle = key(MapText.KEY_TOGGLE, InputConstants.UNKNOWN.getValue(), category);
		ClientChunkEvents.CHUNK_LOAD.register((loaded, chunk) -> SCANNER.enqueue(chunk.getPos().x(), chunk.getPos().z()));
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			tick(client);
			while (open.consumeClick()) {
				if (store != null) {
					client.gui.setScreen(new WorldMapScreen());
				}
			}
			while (mark.consumeClick()) {
				if (store != null && client.player != null) {
					client.gui.setScreen(new WaypointScreen(null, client.player.blockPosition(), null));
				}
			}
			while (zoomIn.consumeClick()) {
				zoom(true);
			}
			while (zoomOut.consumeClick()) {
				zoom(false);
			}
			while (toggle.consumeClick()) {
				ClientConfig.get().map.minimap = !ClientConfig.get().map.minimap;
				ClientConfig.get().save();
			}
		});
		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> client.execute(ClientMap::close));
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, HeMiCraft.id("minimap"), new MinimapHud());
	}

	private static KeyMapping key(String name, int code, KeyMapping.Category category) {
		return KeyMappingHelper.registerKeyMapping(new KeyMapping(name, code, category));
	}

	private static void zoom(boolean in) {
		ClientConfig.get().map.zoom(in);
		ClientConfig.get().save();
	}

	static @Nullable MapStore store() {
		return store;
	}

	static Waypoints waypoints() {
		return waypoints;
	}

	static MachineMarks machines() {
		return machines;
	}

	/** Whether the cave map is the useful one here. */
	static boolean underground() {
		return underground;
	}

	private static void tick(Minecraft client) {
		LocalPlayer player = client.player;
		if (client.level == null || player == null) {
			close();
			return;
		}
		if (store == null) {
			store = MapStore.open(client);
			waypoints = new Waypoints(store.root);
			machines = new MachineMarks(store.root);
		}
		if (level != client.level) {
			level = client.level;
			lastCaveScan = null;
			SCANNER.clear();
			int distance = client.options.getEffectiveRenderDistance();
			for (int x = -distance; x <= distance; x++) {
				for (int z = -distance; z <= distance; z++) {
					SCANNER.enqueue(player.chunkPosition().x() + x, player.chunkPosition().z() + z);
				}
			}
		}
		SCANNER.tick(store, level, player);
		roof(player);
		if (player.tickCount % 40 == 0) {
			machines.scan(level, player.chunkPosition(), client.options.getEffectiveRenderDistance());
		}
		if (underground && !SCANNER.exploring() && player.tickCount % 10 == 0 && (player.tickCount % 60 == 0 || !player.blockPosition().equals(lastCaveScan))) {
			lastCaveScan = player.blockPosition();
			SCANNER.explore(lastCaveScan);
		}
		if (SCANNER.exploring()) {
			SCANNER.caves(store, level);
		}
		if (player.isDeadOrDying() && !dead && dev.hemicraft.client.ClientConfig.get().map.deathMarker) {
			waypoints.death(level, player.blockPosition(), Component.translatable(MapText.DEATH).getString());
		}
		dead = player.isDeadOrDying();
		waypoints.reached(level, player.blockPosition());
		if (player.tickCount % SAVE_INTERVAL == 0) {
			store.save();
			machines.save();
		}
	}

	/** Under a roof for half a second: cave map; the same time under the sky: surface map. */
	private static void roof(LocalPlayer player) {
		BlockPos eye = BlockPos.containing(player.getEyePosition());
		boolean roof = ClientConfig.get().map.caves && (level.dimensionType().hasCeiling()
			|| level.getBrightness(LightLayer.SKY, eye) == 0
				&& eye.getY() < level.getHeight(Heightmap.Types.MOTION_BLOCKING, eye.getX(), eye.getZ()) - 1);
		roofTicks = roof == underground ? 0 : roofTicks + 1;
		if (roofTicks > 10) {
			underground = roof;
			roofTicks = 0;
		}
	}

	private static void close() {
		if (store != null) {
			machines.save();
			store.close();
			store = null;
			waypoints = null;
			machines = null;
			level = null;
			underground = false;
			SCANNER.clear();
		}
	}
}

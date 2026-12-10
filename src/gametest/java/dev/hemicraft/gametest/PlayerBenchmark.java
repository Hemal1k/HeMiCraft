package dev.hemicraft.gametest;

import dev.hemicraft.HeMiCraft;
import dev.hemicraft.client.ClientConfig;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import jdk.jfr.Configuration;
import jdk.jfr.Recording;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordedFrame;
import jdk.jfr.consumer.RecordingFile;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.InactivityFpsLimit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/**
 * {@code gradlew runBenchmark}: a player in the normal game with the render distance at its maximum waits for the land
 * around, stands still, flies over new land and visits a cave. Prints frame and tick times and what the profiler saw of
 * this mod, then closes the game. (The client game tests hold the server thread back, so they cannot measure this.)
 */
public final class PlayerBenchmark implements ClientModInitializer {
	private static final int DISTANCE = 32;
	private static final String MOD = "hemicraft";

	private record Phase(String name, int ticks, double speed) {
	}

	private static final List<Phase> PHASES = List.of(
		new Phase("loading the start", 900, 0),
		new Phase("standing still", 300, 0),
		new Phase("elytra flight", 1200, 30),
		new Phase("after the flight", 400, 0),
		new Phase("in a cave", 400, -1));

	private final Times frames = new Times();
	private final Times clientTicks = new Times();
	private final Times serverTicks = new Times();
	private final AtomicInteger generated = new AtomicInteger();
	private long lastFrame;
	private long clientStart;
	private long serverStart;
	private int phase = -1;
	private int left;
	private boolean creating;
	private Recording recording;
	private long cpu;

	@Override
	public void onInitializeClient() {
		if (!Boolean.getBoolean("hemicraft.benchmark")) {
			return;
		}
		HudElementRegistry.addLast(HeMiCraft.id("benchmark"), (graphics, delta) -> {
			long now = System.nanoTime();
			frames.add(now - lastFrame);
			lastFrame = now;
		});
		ServerChunkEvents.CHUNK_LOAD.register((level, chunk, fresh) -> {
			if (fresh) {
				generated.incrementAndGet();
			}
		});
		ClientTickEvents.START_CLIENT_TICK.register(client -> clientStart = System.nanoTime());
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			clientTicks.add(System.nanoTime() - clientStart);
			try {
				tick(client);
			} catch (Exception e) {
				throw new AssertionError(e);
			}
		});
		ServerTickEvents.START_SERVER_TICK.register(server -> serverStart = System.nanoTime());
		ServerTickEvents.END_SERVER_TICK.register(server -> serverTicks.add(System.nanoTime() - serverStart));
	}

	private void tick(Minecraft client) throws Exception {
		if (client.level == null || client.player == null) {
			if (client.gui.screen() instanceof TitleScreen && !creating) {
				creating = true;
				start(client);
			}
			return;
		}
		if (phase < 0 || --left <= 0) {
			if (phase >= 0) {
				finish(client);
			}
			if (++phase == PHASES.size()) {
				client.stop();
				return;
			}
			begin(client);
		}
		double speed = PHASES.get(phase).speed;
		if (speed > 0) {
			client.player.setDeltaMovement(0, 0, 0);
			client.player.setPos(client.player.getX() + speed / 20, 200, client.player.getZ());
		}
	}

	private static void start(Minecraft client) {
		client.options.renderDistance().set(DISTANCE);
		client.options.simulationDistance().set(12);
		client.options.framerateLimit().set(260);
		client.options.enableVsync().set(false);
		client.options.inactivityFpsLimit().set(InactivityFpsLimit.MINIMIZED);
		client.options.pauseOnLostFocus = false;
		ClientConfig.get().map.minimap = true;
		client.createWorldOpenFlows().createFreshLevel("benchmark" + System.currentTimeMillis(),
			new LevelSettings("Benchmark", GameType.CREATIVE, LevelSettings.DifficultySettings.DEFAULT, true, WorldDataConfiguration.DEFAULT),
			new WorldOptions("unified".hashCode(), true, false), WorldPresets::createNormalWorldDimensions, client.gui.screen());
	}

	private void begin(Minecraft client) throws Exception {
		if (PHASES.get(phase).speed < 0) {
			client.player.connection.sendCommand("gamemode spectator");
			client.player.connection.sendCommand("tp 0 20 0");
		}
		left = PHASES.get(phase).ticks;
		frames.clear();
		clientTicks.clear();
		serverTicks.clear();
		generated.set(0);
		cpu = cpu();
		recording = new Recording(Configuration.getConfiguration("profile"));
		recording.enable("jdk.ExecutionSample").withPeriod(Duration.ofMillis(5));
		recording.start();
	}

	private static long cpu() {
		return ((com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean()).getProcessCpuTime();
	}

	private void finish(Minecraft client) throws Exception {
		Phase done = PHASES.get(phase);
		String times = "frames " + frames + " | client ticks " + clientTicks + " | server ticks " + serverTicks;
		long cores = (cpu() - cpu) / 1_000_000 * 100 / (done.ticks * 50L);
		recording.stop();
		Path file = Files.createTempFile("bench", ".jfr");
		recording.dump(file);
		recording.close();
		HeMiCraft.LOGGER.info("BENCH == {}: {}", done.name, times);
		HeMiCraft.LOGGER.info("BENCH    {} new chunks per second, {} % of one core, {} chunks around the player, at {}",
			generated.get() * 20 / done.ticks, cores, client.level.getChunkSource().getLoadedChunksCount(), client.player.blockPosition());
		report(file);
		Files.delete(file);
		lastFrame = System.nanoTime();
	}

	private static void report(Path file) throws java.io.IOException {
		Map<String, Integer> threads = new HashMap<>();
		Map<String, Integer> ours = new HashMap<>();
		Map<String, Integer> work = new HashMap<>();
		Set<String> workers = new HashSet<>();
		Map<String, Integer> places = new HashMap<>();
		try (RecordingFile events = new RecordingFile(file)) {
			while (events.hasMoreEvents()) {
				RecordedEvent event = events.readEvent();
				if (!event.getEventType().getName().equals("jdk.ExecutionSample") || event.getStackTrace() == null
						|| event.getThread("sampledThread") == null) {
					continue;
				}
				String thread = String.valueOf(event.getThread("sampledThread").getJavaName()).replaceAll("-?\\d+$", "");
				threads.merge(thread, 1, Integer::sum);
				if (thread.startsWith("Worker")) {
					workers.add(event.getThread("sampledThread").getJavaName());
					Set<String> all = new HashSet<>();
					for (RecordedFrame frame : event.getStackTrace().getFrames()) {
						String type = frame.getMethod().getType().getName();
						if (type.contains(".level.") && all.add(type.substring(type.lastIndexOf('.') + 1) + "." + frame.getMethod().getName())) {
							break;
						}
					}
					all.forEach(name -> work.merge("self " + name, 1, Integer::sum));
					all.clear();
					for (RecordedFrame frame : event.getStackTrace().getFrames()) {
						String type = frame.getMethod().getType().getName();
						if (type.contains(".level.")) {
							all.add(type.substring(type.lastIndexOf('.') + 1) + "." + frame.getMethod().getName());
						}
					}
					all.forEach(name -> work.merge("in " + name, 1, Integer::sum));
				}
				Set<String> seen = new HashSet<>();
				for (RecordedFrame frame : event.getStackTrace().getFrames()) {
					String method = frame.getMethod().getType().getName() + "." + frame.getMethod().getName();
					if (method.contains(MOD) && !method.contains("gametest") && seen.add(method)) {
						if (seen.size() == 1) {
							ours.merge(thread, 1, Integer::sum);
						}
						places.merge(thread + " " + method.replace("dev.hemicraft.", ""), 1, Integer::sum);
					}
				}
			}
		}
		HeMiCraft.LOGGER.info("BENCH    {} workers", workers.size());
		work.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(25).forEach(entry -> HeMiCraft.LOGGER.info(
			"BENCHW     {} {}", entry.getValue(), entry.getKey()));
		threads.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(5).forEach(entry -> HeMiCraft.LOGGER.info(
			"BENCH    {}: {} samples, this mod {}", entry.getKey(), entry.getValue(), ours.getOrDefault(entry.getKey(), 0)));
		places.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(16).forEach(entry -> HeMiCraft.LOGGER.info(
			"BENCH      {} {}", entry.getValue(), entry.getKey()));
	}

	/** Durations in nanoseconds. */
	private static final class Times {
		private long[] values = new long[1024];
		private int size;

		synchronized void add(long value) {
			if (size == values.length) {
				values = Arrays.copyOf(values, size * 2);
			}
			values[size++] = value;
		}

		synchronized void clear() {
			size = 0;
		}

		@Override
		public synchronized String toString() {
			if (size == 0) {
				return "none";
			}
			long[] sorted = Arrays.copyOf(values, size);
			Arrays.sort(sorted);
			return String.format(java.util.Locale.ROOT, "%d mean %.2f p50 %.2f p99 %.2f max %.1f ms", size, Arrays.stream(sorted).average().orElse(0) / 1e6,
				sorted[size / 2] / 1e6, sorted[size * 99 / 100] / 1e6, sorted[size - 1] / 1e6);
		}
	}
}

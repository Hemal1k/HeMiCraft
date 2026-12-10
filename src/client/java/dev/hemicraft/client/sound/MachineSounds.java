package dev.hemicraft.client.sound;

import dev.hemicraft.HeMiCraft;
import dev.hemicraft.client.ClientConfig;
import dev.hemicraft.logistics.engine.EngineBlock;
import dev.hemicraft.machine.HorizontalMachineBlock;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Working machines can be heard close by. Of each kind of sound only the nearest machine is heard, so a hall full of
 * macerators is as quiet as one.
 */
public final class MachineSounds {
	/** Blocks; the same distance is in sounds.json. */
	public static final int RANGE = 10;
	private static final int SCAN_TICKS = 10;
	private static final float VOLUME = 0.35F;
	private static final float FADE = 0.03F;

	/** The sounds with the machines that make them. */
	public enum Kind {
		HUM("machine_hum", "Machine hums", "auto_crafter", "canning_machine", "electric_furnace", "extractor", "farming_machine", "filler", "induction_furnace", "mass_fabricator"),
		GRIND("machine_grind", "Machine grinds", "industrial_plant", "macerator", "recycler", "quarry", "mining_well"),
		BURN("machine_burn", "Burner roars", "generator", "geothermal_generator", "refinery"),
		PISTON("machine_piston", "Piston thumps", "compressor", "redstone_engine", "combustion_engine"),
		REACTOR("machine_reactor", "Reactor drones", "nuclear_reactor");

		public final String id;
		public final String subtitle;
		private final List<String> machines;
		private final SoundEvent event;

		Kind(String id, String subtitle, String... machines) {
			this.id = id;
			this.subtitle = subtitle;
			this.machines = List.of(machines);
			this.event = SoundEvent.createVariableRangeEvent(HeMiCraft.id(id));
		}

		public String subtitleKey() {
			return "subtitles.hemicraft." + id;
		}
	}

	private static final Map<Kind, Loop> PLAYING = new EnumMap<>(Kind.class);

	private MachineSounds() {
	}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (client.level == null || client.player == null) {
				PLAYING.clear();
			} else if (client.level.getGameTime() % SCAN_TICKS == 0 && !client.isPaused()) {
				update(client);
			}
		});
	}

	/** Which sounds can be heard now. */
	public static List<Kind> playing() {
		return PLAYING.entrySet().stream().filter(entry -> entry.getValue().source != null).map(Map.Entry::getKey).toList();
	}

	private static void update(Minecraft client) {
		Map<Kind, BlockPos> nearest = ClientConfig.get().machineSounds ? nearest(client) : Map.of();
		PLAYING.values().removeIf(loop -> loop.isStopped() || !client.getSoundManager().isActive(loop));
		for (Kind kind : Kind.values()) {
			BlockPos pos = nearest.get(kind);
			Loop loop = PLAYING.get(kind);
			if (loop != null) {
				loop.source = pos;
			} else if (pos != null) {
				loop = new Loop(kind, pos);
				PLAYING.put(kind, loop);
				client.getSoundManager().play(loop);
			}
		}
	}

	private static Map<Kind, BlockPos> nearest(Minecraft client) {
		Map<Kind, BlockPos> nearest = new EnumMap<>(Kind.class);
		Vec3 ear = client.player.getEyePosition();
		int minX = (int) Math.floor(ear.x - RANGE) >> 4;
		int maxX = (int) Math.floor(ear.x + RANGE) >> 4;
		int minZ = (int) Math.floor(ear.z - RANGE) >> 4;
		int maxZ = (int) Math.floor(ear.z + RANGE) >> 4;
		for (int x = minX; x <= maxX; x++) {
			for (int z = minZ; z <= maxZ; z++) {
				if (!client.level.hasChunk(x, z)) {
					continue;
				}
				for (BlockEntity entity : client.level.getChunk(x, z).getBlockEntities().values()) {
					BlockPos pos = entity.getBlockPos();
					double distance = pos.distToCenterSqr(ear);
					if (distance > RANGE * RANGE || !working(entity.getBlockState())) {
						continue;
					}
					Kind kind = kind(entity.getBlockState());
					BlockPos other = kind == null ? null : nearest.get(kind);
					if (kind != null && (other == null || other.distToCenterSqr(ear) > distance)) {
						nearest.put(kind, pos);
					}
				}
			}
		}
		return nearest;
	}

	private static boolean working(BlockState state) {
		return state.getValueOrElse(HorizontalMachineBlock.ACTIVE, false) || state.getValueOrElse(EngineBlock.STAGE, 0) > 0;
	}

	private static @Nullable Kind kind(BlockState state) {
		String name = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
		return Stream.of(Kind.values()).filter(kind -> kind.machines.contains(name)).findFirst().orElse(null);
	}

	/** Fades in, follows the nearest machine and fades out when there is none. */
	private static final class Loop extends AbstractTickableSoundInstance {
		private @Nullable BlockPos source;

		private Loop(Kind kind, BlockPos source) {
			super(kind.event, SoundSource.BLOCKS, RandomSource.create());
			this.source = source;
			x = source.getX() + 0.5;
			y = source.getY() + 0.5;
			z = source.getZ() + 0.5;
			looping = true;
			volume = 0.01F;
		}

		@Override
		public void tick() {
			if (source != null) {
				x += (source.getX() + 0.5 - x) * 0.2;
				y += (source.getY() + 0.5 - y) * 0.2;
				z += (source.getZ() + 0.5 - z) * 0.2;
				volume = Math.min(VOLUME, volume + FADE);
			} else {
				volume -= FADE;
				if (volume <= 0) {
					volume = 0;
					stop();
				}
			}
		}
	}
}

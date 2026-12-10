package dev.hemicraft.teleport;

import dev.hemicraft.api.redstone.RedstoneInput;
import dev.hemicraft.energy.storage.StorageBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * Teleporter state: the linked target and a short cooldown. Energy is taken straight from the energy storage blocks
 * (BatBox, CESU, MFE, MFSU) touching the teleporter, as in IC2; cost {@code 5 W (d + 10)^0.7} EU (ADR-0025).
 */
public class TeleporterBlockEntity extends BlockEntity {
	public static final int CHECK_INTERVAL = 10;
	public static final int COOLDOWN = 40;

	private @Nullable BlockPos target;
	private int cooldown;

	public TeleporterBlockEntity(BlockPos pos, BlockState state) {
		super(TeleportContent.TELEPORTER_ENTITY, pos, state);
	}

	public @Nullable BlockPos target() {
		return target;
	}

	public void setTarget(@Nullable BlockPos target) {
		this.target = target;
		setChanged();
	}

	void serverTick(ServerLevel level) {
		if (cooldown > 0) {
			cooldown--;
			return;
		}
		if ((level.getGameTime() + worldPosition.asLong()) % CHECK_INTERVAL != 0 || target == null
			|| !RedstoneInput.powered(level, worldPosition)) {
			return;
		}
		teleport(level);
	}

	/** Sends every living entity standing on the pad; returns how many went. */
	public int teleport(ServerLevel level) {
		BlockPos to = target;
		if (to == null || !(level.getBlockEntity(to) instanceof TeleporterBlockEntity destination)
			|| !free(level, to.above()) || !free(level, to.above(2))) {
			return 0;
		}
		AABB pad = new AABB(worldPosition.above()).setMaxY(worldPosition.getY() + 3.0);
		List<LivingEntity> riders = level.getEntitiesOfClass(LivingEntity.class, pad, LivingEntity::isAlive);
		double distance = Math.sqrt(worldPosition.distSqr(to));
		int sent = 0;
		for (LivingEntity entity : riders) {
			if (!drain(level, cost(weight(entity), distance))) {
				continue;
			}
			effects(level, entity);
			entity.teleportTo(to.getX() + 0.5, to.getY() + 1.0, to.getZ() + 0.5);
			entity.resetFallDistance();
			effects(level, entity);
			sent++;
		}
		if (sent > 0) {
			cooldown = COOLDOWN;
			destination.cooldown = COOLDOWN;
			destination.setChanged();
			setChanged();
		}
		return sent;
	}

	/** Room for a head as well as for feet. */
	private static boolean free(ServerLevel level, BlockPos pos) {
		return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
	}

	/** IC2 weight: animal 100, monster 500, player 1000 + 100 per armour piece + 100 per full stack carried. */
	public static int weight(LivingEntity entity) {
		if (entity instanceof Player player) {
			int weight = 1000;
			for (EquipmentSlot slot : EquipmentSlot.VALUES) {
				if (slot.isArmor() && !player.getItemBySlot(slot).isEmpty()) {
					weight += 100;
				}
			}
			for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
				if (!stack.isEmpty() && stack.getCount() >= stack.getMaxStackSize()) {
					weight += 100;
				}
			}
			return weight;
		}
		return entity instanceof Enemy ? 500 : entity instanceof Animal ? 100 : 200;
	}

	public static long cost(int weight, double distance) {
		return (long) Math.floor(5.0 * weight * Math.pow(Math.floor(distance) + 10.0, 0.7));
	}

	/** Takes {@code cost} EU from the neighbouring storage blocks, all or nothing. */
	private boolean drain(ServerLevel level, long cost) {
		List<StorageBlockEntity> storages = new ArrayList<>();
		long available = 0;
		for (Direction direction : Direction.values()) {
			if (level.getBlockEntity(worldPosition.relative(direction)) instanceof StorageBlockEntity storage) {
				storages.add(storage);
				available += storage.energy().stored();
			}
		}
		if (available < cost) {
			return false;
		}
		long left = cost;
		for (StorageBlockEntity storage : storages) {
			left -= storage.energy().take(left);
			storage.setChanged();
		}
		return true;
	}

	private static void effects(ServerLevel level, LivingEntity entity) {
		level.sendParticles(ParticleTypes.PORTAL, entity.getX(), entity.getY() + 1.0, entity.getZ(), 40, 0.4, 0.8, 0.4, 0.2);
		level.playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.BLOCKS,
			1.0F, 1.0F);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		target = input.getLong("target").map(BlockPos::of).orElse(null);
		cooldown = input.getIntOr("cooldown", 0);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		if (target != null) {
			output.putLong("target", target.asLong());
		}
		output.putInt("cooldown", cooldown);
	}
}

package dev.hemicraft.energy.pad;

import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.energy.EnergyContent;
import dev.hemicraft.machine.EnergyBuffer;
import dev.hemicraft.machine.ItemEnergy;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;

/**
 * Charge pad (ADR-0069): charges the armour, tools and batteries of whoever stands on it, up to {@link #RATE} EU/t, from a
 * 40 000 EU buffer that takes medium voltage from cables.
 */
public class ChargePadBlockEntity extends BlockEntity {
	public static final long CAPACITY = 40_000;
	public static final long RATE = 128;

	private final EnergyBuffer energy;

	public ChargePadBlockEntity(BlockPos pos, BlockState state) {
		super(EnergyContent.CHARGE_PAD_ENTITY, pos, state);
		this.energy = new EnergyBuffer(CAPACITY, EnergyTier.MV, EnergyTier.MV.packet(), EnergyTier.MV, 0, this,
			() -> level == null ? 0 : level.getGameTime(), this::setChanged);
	}

	public EnergyBuffer energy() {
		return energy;
	}

	/** Charges what the player carries and wears; returns the EU given. */
	public long charge(Player player) {
		long left = RATE;
		Inventory inventory = player.getInventory();
		for (int slot = 0; slot < inventory.getContainerSize() && left > 0 && energy.stored() > 0; slot++) {
			if (ItemEnergy.isEnergyItem(inventory.getItem(slot))) {
				left -= ItemEnergy.charge(inventory, slot, energy, left);
			}
		}
		return RATE - left;
	}

	static void tick(Level level, BlockPos pos, BlockState state, ChargePadBlockEntity pad) {
		if (!(level instanceof ServerLevel) || pad.energy.stored() <= 0) {
			return;
		}
		boolean charging = false;
		for (Player player : level.getEntitiesOfClass(Player.class, new AABB(pos.above()).inflate(0, 0.5, 0).move(0, -0.3, 0))) {
			charging |= pad.charge(player) > 0;
		}
		if (charging != state.getValue(ChargePadBlock.ACTIVE)) {
			level.setBlock(pos, state.setValue(ChargePadBlock.ACTIVE, charging), 3);
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		energy.load(input);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		energy.save(output);
	}
}

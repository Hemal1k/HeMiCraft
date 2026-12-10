package dev.hemicraft.energy.generator;

import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.energy.EnergyContent;
import dev.hemicraft.energy.net.EnergyNets;
import dev.hemicraft.machine.MachineBlockEntity;
import dev.hemicraft.machine.MachineLayout;
import dev.hemicraft.machine.MachineMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Endless energy for testing: one packet of the selected tier per tick on every face. Using the block cycles the tier. */
public class CreativeGeneratorBlockEntity extends MachineBlockEntity {
	private EnergyTier tier = EnergyTier.LV;

	public CreativeGeneratorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state, EnergyTier.IV.packet(), EnergyTier.ULV, 0, EnergyTier.LV, EnergyTier.LV.packet());
		rate = (int) (EnergyTier.LV.packet() * 10);
	}

	public EnergyTier tier() {
		return tier;
	}

	public void setTier(EnergyTier tier) {
		this.tier = tier;
		energy.setRates(EnergyTier.ULV, 0, tier, tier.packet());
		rate = (int) (tier.packet() * 10);
		setChanged();
		if (level != null) {
			EnergyNets.markDirty(level);
		}
	}

	/** Next tier, wrapping from the highest back to ULV. */
	public EnergyTier cycleTier() {
		EnergyTier[] tiers = EnergyTier.values();
		setTier(tiers[(tier.ordinal() + 1) % tiers.length]);
		return tier;
	}

	@Override
	public MachineLayout layout() {
		return EnergyContent.TRANSFORMER_LAYOUT;
	}

	@Override
	protected MenuType<MachineMenu> menuType() {
		return EnergyContent.TRANSFORMER_MENU;
	}

	@Override
	protected boolean inputFace(Direction side) {
		return false;
	}

	@Override
	protected boolean outputFace(Direction side) {
		return true;
	}

	@Override
	protected void tick(ServerLevel level) {
		energy.setStored(energy.capacity());
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		int ordinal = input.getIntOr("tier", EnergyTier.LV.ordinal());
		EnergyTier[] tiers = EnergyTier.values();
		tier = tiers[Math.max(0, Math.min(tiers.length - 1, ordinal))];
		energy.setRates(EnergyTier.ULV, 0, tier, tier.packet());
		rate = (int) (tier.packet() * 10);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("tier", tier.ordinal());
	}
}

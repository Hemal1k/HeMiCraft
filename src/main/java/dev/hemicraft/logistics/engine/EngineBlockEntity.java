package dev.hemicraft.logistics.engine;

import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.core.config.CommonConfig;
import dev.hemicraft.machine.DirectionalMachineBlock;
import dev.hemicraft.machine.MachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * BuildCraft-style engine producing EU, pushed out of its front face.
 *
 * <p>Heat runs from {@link #MIN_HEAT} to {@link #MAX_HEAT}. A running engine warms up to {@link #IDEAL_HEAT}, giving
 * from 20 % of its power when cold to full power once warm. If its energy is not taken away it keeps heating; at the
 * maximum it overheats and stops until it has cooled back to the ideal heat, or explodes when the server config says
 * so ({@code logistics.engineOverheatExplode}). Engines that need coolant also heat beyond the ideal while working.
 */
public abstract class EngineBlockEntity extends MachineBlockEntity {
	public static final double MIN_HEAT = 20;
	public static final double IDEAL_HEAT = 100;
	public static final double MAX_HEAT = 250;
	/** Passive cooling per tick while not running. */
	public static final double COOLING = 0.25;
	public static final long CAPACITY = 1_000;

	protected double heat = MIN_HEAT;
	private boolean overheated;
	private long milliCarry;

	protected EngineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state, CAPACITY, EnergyTier.ULV, 0, EnergyTier.LV, EnergyTier.LV.packet());
	}

	/** Whether the engine can work this tick (fuel, redstone signal); must not use anything up. */
	protected abstract boolean canRun(ServerLevel level);

	/** Uses up fuel for one tick of work and returns the full-power output in milli-EU. */
	protected abstract long burn(ServerLevel level);

	/** Heat gained per tick of work. */
	protected abstract double heatGain();

	/** Whether the engine can overheat at all (redstone engines cannot). */
	protected boolean canOverheat() {
		return true;
	}

	/** Engines that heat beyond the ideal while working and need coolant to stay there. */
	protected boolean needsCoolant() {
		return false;
	}

	/** Takes coolant to remove heat above the ideal; returns the heat removed this tick. */
	protected double cool(ServerLevel level) {
		return 0;
	}

	public double heat() {
		return heat;
	}

	public boolean overheated() {
		return overheated;
	}

	protected Direction front() {
		return getBlockState().getValue(DirectionalMachineBlock.FACING);
	}

	@Override
	protected boolean outputFace(Direction side) {
		return side == front();
	}

	/** Power factor from heat: 20 % cold, 100 % at the ideal heat and above. */
	public double efficiency() {
		return Math.max(0.2, Math.min(1.0, heat / IDEAL_HEAT));
	}

	@Override
	protected void tick(ServerLevel level) {
		if (overheated && heat <= IDEAL_HEAT) {
			overheated = false;
		}
		boolean blocked = energy.stored() >= energy.capacity();
		boolean running = !overheated && canRun(level);
		long milli = 0;
		if (running && !blocked) {
			milli = (long) (burn(level) * efficiency());
			if (heat < IDEAL_HEAT || needsCoolant()) {
				heat += heatGain();
			}
		} else if (running) {
			heat += heatGain() * 2; // energy is not taken away: the engine strains
		} else {
			heat -= COOLING;
		}
		if (heat > IDEAL_HEAT && needsCoolant()) {
			heat -= cool(level);
		}
		if (!canOverheat()) {
			heat = Math.min(heat, MAX_HEAT - 1);
		}
		heat = Math.max(MIN_HEAT, Math.min(MAX_HEAT, heat));
		if (heat >= MAX_HEAT && !overheated) {
			overheated = true;
			if (CommonConfig.get().logistics.engineOverheatExplode) {
				level.removeBlock(worldPosition, false);
				level.explode(null, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, 3.0F,
					Level.ExplosionInteraction.BLOCK);
				return;
			}
		}
		milliCarry += milli;
		if (milliCarry >= 1000) {
			energy.generate(milliCarry / 1000);
			milliCarry %= 1000;
		}
		rate = (int) (milli / 100);
		mode = (int) heat;
		updateStage(level);
		setChanged();
	}

	private void updateStage(ServerLevel level) {
		int stage = heat < 50 ? 0 : heat < IDEAL_HEAT ? 1 : heat < 200 ? 2 : 3;
		BlockState state = getBlockState();
		if (state.hasProperty(EngineBlock.STAGE) && state.getValue(EngineBlock.STAGE) != stage) {
			level.setBlock(worldPosition, state.setValue(EngineBlock.STAGE, stage), Block.UPDATE_CLIENTS);
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		heat = input.getIntOr("heat", (int) MIN_HEAT * 100) / 100.0;
		overheated = input.getBooleanOr("overheated", false);
		milliCarry = input.getLongOr("milli_carry", 0);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("heat", (int) (heat * 100));
		output.putBoolean("overheated", overheated);
		output.putLong("milli_carry", milliCarry);
	}
}

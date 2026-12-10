package dev.hemicraft.energy.generator;

import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.energy.EnergyContent;
import dev.hemicraft.machine.MachineLayout;
import dev.hemicraft.machine.MachineMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

/**
 * Generators that need no fuel: solar panel, water mill and wind mill (IC2 Classic formulas, energy.md §6). Their
 * surroundings are sampled every {@link Kind#interval} ticks (staggered by position) and the result is produced every
 * tick until the next sample.
 */
public class PassiveGeneratorBlockEntity extends BaseGeneratorBlockEntity {
	public static final int CHARGE_SLOT = 0;

	public enum Kind {
		SOLAR(20),
		WATER(20),
		WIND(128);

		final int interval;

		Kind(int interval) {
			this.interval = interval;
		}
	}

	private final Kind kind;
	private long sampledMilli = -1;

	public PassiveGeneratorBlockEntity(BlockEntityType<?> type, Kind kind, BlockPos pos, BlockState state) {
		super(type, pos, state, 100, EnergyTier.LV, EnergyTier.LV.packet());
		this.kind = kind;
	}

	@Override
	public MachineLayout layout() {
		return EnergyContent.PASSIVE_LAYOUT;
	}

	@Override
	protected MenuType<MachineMenu> menuType() {
		return EnergyContent.PASSIVE_MENU;
	}

	@Override
	protected int chargeSlot() {
		return CHARGE_SLOT;
	}

	@Override
	protected long produceMilli(ServerLevel level) {
		if (sampledMilli < 0 || (level.getGameTime() + worldPosition.hashCode()) % kind.interval == 0) {
			sampledMilli = switch (kind) {
				case SOLAR -> solar(level, worldPosition);
				case WATER -> water(level, worldPosition);
				case WIND -> wind(level, worldPosition);
			};
		}
		return sampledMilli;
	}

	/** 1 EU/t with a clear view of the sky in daylight, unless it rains on the panel. */
	public static long solar(ServerLevel level, BlockPos pos) {
		BlockPos above = pos.above();
		boolean sunny = level.canSeeSky(above) && level.isBrightOutside() && !level.isRainingAt(above);
		return sunny ? 1000 : 0;
	}

	/** 0.04 EU/t per water block (source or flowing) in the 3×3×3 cube around the mill. */
	public static long water(ServerLevel level, BlockPos pos) {
		int water = 0;
		for (BlockPos near : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
			FluidState fluid = level.getFluidState(near);
			if (fluid.is(Fluids.WATER) || fluid.is(Fluids.FLOWING_WATER)) {
				water++;
			}
		}
		return water * 40L;
	}

	/**
	 * Height above sea level minus obstructions (non-air blocks in a 9×7×9 box), 1/30 EU/t per block, ×1.2 in rain
	 * and ×1.5 in thunder, capped at 10 EU/t.
	 */
	public static long wind(ServerLevel level, BlockPos pos) {
		int obstructions = 0;
		for (BlockPos near : BlockPos.betweenClosed(pos.offset(-4, -2, -4), pos.offset(4, 4, 4))) {
			if (!near.equals(pos) && !level.getBlockState(near).isAir()) {
				obstructions++;
			}
		}
		int height = pos.getY() - 64 - obstructions;
		if (height <= 0) {
			return 0;
		}
		double weather = level.isThundering() ? 1.5 : level.isRaining() ? 1.2 : 1.0;
		return Math.min(10_000, (long) (height * 1000 / 30.0 * weather));
	}
}

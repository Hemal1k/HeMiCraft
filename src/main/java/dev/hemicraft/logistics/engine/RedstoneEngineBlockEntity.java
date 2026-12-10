package dev.hemicraft.logistics.engine;

import dev.hemicraft.api.redstone.RedstoneInput;
import dev.hemicraft.logistics.LogisticsContent;
import dev.hemicraft.machine.MachineLayout;
import dev.hemicraft.machine.MachineMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Runs on a redstone signal alone: 0.25 EU/t when warm. Cannot overheat. */
public class RedstoneEngineBlockEntity extends EngineBlockEntity {
	public static final long MILLI_EU_PER_TICK = 250;

	public RedstoneEngineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
	}

	@Override
	public MachineLayout layout() {
		return LogisticsContent.REDSTONE_ENGINE_LAYOUT;
	}

	@Override
	protected MenuType<MachineMenu> menuType() {
		return LogisticsContent.REDSTONE_ENGINE_MENU;
	}

	@Override
	protected boolean canRun(ServerLevel level) {
		return RedstoneInput.powered(level, worldPosition);
	}

	@Override
	protected long burn(ServerLevel level) {
		return MILLI_EU_PER_TICK;
	}

	@Override
	protected double heatGain() {
		return 0.1;
	}

	@Override
	protected boolean canOverheat() {
		return false;
	}
}

package dev.hemicraft.energy.generator;

import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.energy.EnergyContent;
import dev.hemicraft.machine.MachineLayout;
import dev.hemicraft.machine.MachineMenu;
import dev.hemicraft.materials.Materials;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Burns furnace fuel: 10 EU/t for a quarter of the furnace burn time (coal = 4 000 EU). Electrotine dust burns for
 * 200 ticks (2 000 EU), which gives Project Red's electrotine a place in the unified energy chain.
 */
public class GeneratorBlockEntity extends BaseGeneratorBlockEntity {
	public static final int FUEL_SLOT = 0;
	public static final int CHARGE_SLOT = 1;
	public static final long EU_PER_TICK = 10;
	public static final int ELECTROTINE_BURN_TICKS = 200;
	/** Lava is worth the same 10 000 EU per bucket as in the geothermal generator, not a quarter of its furnace time. */
	public static final int LAVA_BURN_TICKS = (int) (GeothermalGeneratorBlockEntity.EU_PER_BUCKET / EU_PER_TICK);

	private int burnLeft;
	private int burnTotal;

	public GeneratorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state, 4_000, EnergyTier.LV, EnergyTier.LV.packet());
	}

	@Override
	public MachineLayout layout() {
		return EnergyContent.GENERATOR_LAYOUT;
	}

	@Override
	protected MenuType<MachineMenu> menuType() {
		return EnergyContent.GENERATOR_MENU;
	}

	@Override
	protected int chargeSlot() {
		return CHARGE_SLOT;
	}

	@Override
	protected boolean isFuel(ItemStack stack) {
		return stack.is(Materials.ELECTROTINE_DUST) || super.isFuel(stack);
	}

	private int burnTicks(ServerLevel level, ItemStack stack) {
		if (stack.is(Materials.ELECTROTINE_DUST)) {
			return ELECTROTINE_BURN_TICKS;
		}
		if (stack.is(Items.LAVA_BUCKET)) {
			return LAVA_BURN_TICKS;
		}
		return furnaceBurnTime(level, stack) / 4;
	}

	@Override
	protected long produceMilli(ServerLevel level) {
		if (burnLeft <= 0) {
			ItemStack fuel = items.get(FUEL_SLOT);
			int ticks = fuel.isEmpty() ? 0 : burnTicks(level, fuel);
			if (ticks <= 0) {
				progress = 0;
				return 0;
			}
			ItemStackTemplate template = fuel.getItem().getCraftingRemainder(fuel);
			ItemStack remainder = template == null ? ItemStack.EMPTY : template.create();
			fuel.shrink(1);
			if (fuel.isEmpty() && !remainder.isEmpty()) {
				items.set(FUEL_SLOT, remainder); // lava bucket leaves the empty bucket
			}
			burnLeft = burnTotal = ticks;
			setChanged();
		}
		burnLeft--;
		progress = burnTotal <= 0 ? 0 : (int) (1000L * burnLeft / burnTotal);
		return EU_PER_TICK * 1000;
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		burnLeft = input.getIntOr("burn_left", 0);
		burnTotal = input.getIntOr("burn_total", 0);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("burn_left", burnLeft);
		output.putInt("burn_total", burnTotal);
	}
}

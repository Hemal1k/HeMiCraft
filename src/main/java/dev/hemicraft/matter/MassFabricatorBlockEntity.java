package dev.hemicraft.matter;

import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.api.redstone.RedstoneInput;
import dev.hemicraft.machine.MachineBlockEntity;
import dev.hemicraft.machine.MachineLayout;
import dev.hemicraft.machine.MachineMenu;
import dev.hemicraft.processing.ProcessingContent;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Turns EU into UU matter (ADR-0022): {@link #COST} EU per unit, HV input, all buffered energy used every tick. Scrap
 * in the amplifier slot is worth {@link #SCRAP_AMPLIFIER} amplifier points (a scrap box nine times that); while there
 * are points, each EU spent also uses one point and counts {@link #AMPLIFIED_FACTOR} times. A redstone signal stops it.
 */
public class MassFabricatorBlockEntity extends MachineBlockEntity {
	public static final long COST = 1_000_000;
	public static final int SCRAP_AMPLIFIER = 5_000;
	public static final int SCRAP_BOX_AMPLIFIER = 45_000;
	public static final int AMPLIFIED_FACTOR = 6;
	public static final long CAPACITY = 8_192;
	public static final int AMPLIFIER_SLOT = 0;
	public static final int OUTPUT_SLOT = 1;

	private long work;
	private int amplifier;

	public MassFabricatorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state, CAPACITY, EnergyTier.HV, CAPACITY, EnergyTier.ULV, 0);
	}

	@Override
	public MachineLayout layout() {
		return MatterContent.MASS_FABRICATOR_LAYOUT;
	}

	@Override
	protected MenuType<MachineMenu> menuType() {
		return MatterContent.MASS_FABRICATOR_MENU;
	}

	/** Amplifier points one item gives, 0 if it is no amplifier. */
	public static int amplifierValue(ItemStack stack) {
		if (stack.is(ProcessingContent.SCRAP)) {
			return SCRAP_AMPLIFIER;
		}
		return stack.is(ProcessingContent.SCRAP_BOX) ? SCRAP_BOX_AMPLIFIER : 0;
	}

	@Override
	protected boolean acceptsInput(int slot, ItemStack stack) {
		return amplifierValue(stack) > 0;
	}

	public long work() {
		return work;
	}

	public int amplifier() {
		return amplifier;
	}

	@Override
	protected void tick(ServerLevel level) {
		rate = 0;
		ItemStack output = getItem(OUTPUT_SLOT);
		boolean room = output.isEmpty() || output.is(MatterContent.UU_MATTER) && output.getCount() < output.getMaxStackSize();
		if (!room || RedstoneInput.powered(level, worldPosition) || energy.stored() <= 0) {
			setActive(level, false);
			return;
		}
		if (amplifier == 0) {
			ItemStack input = getItem(AMPLIFIER_SLOT);
			int value = amplifierValue(input);
			if (value > 0) {
				amplifier = value;
				input.shrink(1);
				setChanged();
			}
		}
		long spent = energy.stored();
		if (!energy.consume(spent)) {
			return;
		}
		long amplified = Math.min(spent, amplifier);
		amplifier -= (int) amplified;
		work += spent + amplified * (AMPLIFIED_FACTOR - 1);
		rate = (int) (spent * 10);
		if (work >= COST) {
			work -= COST;
			if (output.isEmpty()) {
				setItem(OUTPUT_SLOT, new ItemStack(MatterContent.UU_MATTER));
			} else {
				output.grow(1);
			}
		}
		progress = (int) (work * 1000 / COST);
		setActive(level, true);
		setChanged();
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		work = input.getLongOr("work", 0L);
		amplifier = input.getIntOr("amplifier", 0);
		progress = (int) (work * 1000 / COST);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putLong("work", work);
		output.putInt("amplifier", amplifier);
	}
}

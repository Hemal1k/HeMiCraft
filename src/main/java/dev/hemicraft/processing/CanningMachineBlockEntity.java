package dev.hemicraft.processing;

import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.machine.MachineLayout;
import dev.hemicraft.machine.MachineMenu;
import dev.hemicraft.machine.ProcessingMachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Packs food into tin cans (ADR-0035): one food item and as many empty cans as it is worth (one can per two hunger
 * points, at least one) become filled tin cans. 1 EU/t for 100 ticks.
 */
public class CanningMachineBlockEntity extends ProcessingMachineBlockEntity {
	public static final int CAPACITY = 400;
	public static final int TIME = 100;
	public static final long EU_PER_TICK = 1;
	public static final int FOOD_SLOT = 0;
	public static final int CAN_SLOT = 1;
	public static final int DISCHARGE_SLOT = 2;
	public static final int OUTPUT_SLOT = 3;
	public static final int[] INPUT_SLOTS = {FOOD_SLOT, CAN_SLOT};
	public static final int[] UPGRADE_SLOTS = {4, 5, 6, 7};

	public CanningMachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state, CAPACITY, EnergyTier.LV);
	}

	/** How many cans {@code food} fills, or 0 if it cannot be canned. */
	public static int cans(ItemStack food) {
		if (food.isEmpty() || food.is(ProcessingContent.FILLED_TIN_CAN) || food.is(ProcessingContent.CANNING_BLACKLIST)
				|| food.has(DataComponents.USE_REMAINDER) || food.has(DataComponents.BUCKET_ENTITY_DATA)) {
			return 0;
		}
		FoodProperties properties = food.get(DataComponents.FOOD);
		return properties == null ? 0 : Math.max(1, (properties.nutrition() + 1) / 2);
	}

	@Override
	public MachineLayout layout() {
		return ProcessingContent.CANNING_LAYOUT;
	}

	@Override
	protected MenuType<MachineMenu> menuType() {
		return ProcessingContent.CANNING_MENU;
	}

	@Override
	public int baseTime() {
		return TIME;
	}

	@Override
	public long baseEnergyPerTick() {
		return EU_PER_TICK;
	}

	@Override
	protected int[] inputSlots() {
		return INPUT_SLOTS;
	}

	@Override
	protected int outputSlot() {
		return OUTPUT_SLOT;
	}

	@Override
	protected int secondarySlot() {
		return OUTPUT_SLOT;
	}

	@Override
	protected int dischargeSlot() {
		return DISCHARGE_SLOT;
	}

	@Override
	protected int[] upgradeSlots() {
		return UPGRADE_SLOTS;
	}

	@Override
	protected boolean acceptsInput(int slot, ItemStack stack) {
		return slot == CAN_SLOT ? stack.is(ProcessingContent.TIN_CAN) : cans(stack) > 0;
	}

	@Override
	protected @Nullable Operation findOperation(ServerLevel level) {
		int cans = cans(getItem(FOOD_SLOT));
		ItemStack empty = getItem(CAN_SLOT);
		if (cans == 0 || !empty.is(ProcessingContent.TIN_CAN) || empty.getCount() < cans) {
			return null;
		}
		return new Operation(new int[] {1, cans}, new ItemStack(ProcessingContent.FILLED_TIN_CAN, cans), ItemStack.EMPTY, 0F);
	}
}

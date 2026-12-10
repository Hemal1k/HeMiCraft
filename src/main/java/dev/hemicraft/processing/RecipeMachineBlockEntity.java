package dev.hemicraft.processing;

import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.machine.MachineLayout;
import dev.hemicraft.machine.MachineMenu;
import dev.hemicraft.machine.ProcessingMachineBlockEntity;
import dev.hemicraft.machine.recipe.MachineRecipe;
import dev.hemicraft.machine.recipe.MachineRecipeKind;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Macerator, extractor and compressor: one input, one {@link MachineRecipe} per operation, 2 EU/t for 300 ticks. */
public class RecipeMachineBlockEntity extends ProcessingMachineBlockEntity {
	public static final int CAPACITY = 1_200;
	public static final int TIME = 300;
	public static final long EU_PER_TICK = 2;

	private final MachineRecipeKind kind;

	public RecipeMachineBlockEntity(BlockEntityType<?> type, MachineRecipeKind kind, BlockPos pos, BlockState state) {
		this(type, kind, pos, state, CAPACITY, EnergyTier.LV);
	}

	protected RecipeMachineBlockEntity(BlockEntityType<?> type, MachineRecipeKind kind, BlockPos pos, BlockState state, long capacity, EnergyTier tier) {
		super(type, pos, state, capacity, tier);
		this.kind = kind;
	}

	public MachineRecipeKind kind() {
		return kind;
	}

	@Override
	public MachineLayout layout() {
		return ProcessingContent.LAYOUT;
	}

	@Override
	protected MenuType<MachineMenu> menuType() {
		return ProcessingContent.MENU;
	}

	@Override
	public int baseTime() {
		return kind.ticks();
	}

	@Override
	public long baseEnergyPerTick() {
		return kind.euPerTick();
	}

	@Override
	protected int[] inputSlots() {
		return ProcessingContent.INPUT_SLOTS;
	}

	@Override
	protected int outputSlot() {
		return ProcessingContent.OUTPUT_SLOT;
	}

	@Override
	protected int dischargeSlot() {
		return ProcessingContent.DISCHARGE_SLOT;
	}

	@Override
	protected int[] upgradeSlots() {
		return ProcessingContent.UPGRADE_SLOTS;
	}

	@Override
	protected boolean acceptsAutomated(int slot, ItemStack stack) {
		return level instanceof ServerLevel server && server.recipeAccess()
			.getRecipeFor(kind.type(), new SingleRecipeInput(stack.copyWithCount(stack.getMaxStackSize())), server).isPresent();
	}

	@Override
	public boolean oneInput() {
		return true;
	}

	@Override
	protected @Nullable Operation findOperation(ServerLevel level) {
		return operationFor(level, getItem(ProcessingContent.INPUT_SLOT));
	}

	@Override
	public @Nullable Operation operationFor(ServerLevel level, ItemStack input) {
		if (input.isEmpty()) {
			return null;
		}
		SingleRecipeInput recipeInput = new SingleRecipeInput(input);
		return level.recipeAccess().getRecipeFor(kind.type(), recipeInput, level).map(RecipeHolder::value)
			.map(recipe -> new Operation(new int[] {recipe.count()}, recipe.assemble(recipeInput),
				recipe.secondary().map(s -> s.item().create()).orElse(ItemStack.EMPTY),
				recipe.secondary().map(MachineRecipe.Secondary::chance).orElse(0F)))
			.orElse(null);
	}
}

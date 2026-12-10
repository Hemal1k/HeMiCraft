package dev.hemicraft.automation;

import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import dev.hemicraft.core.Protection;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DispenserMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Nine slots used in order by a fake player standing in the deployer's front face: first on an entity in front
 * (shears, buckets, leads), then on the block in front, or, when that space is empty, on the block behind it so blocks
 * and seeds are placed into the space. The first slot whose use does something ends the activation.
 */
public class DeployerBlockEntity extends BaseContainerBlockEntity {
	public static final int SLOTS = 9;
	private NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);

	public DeployerBlockEntity(BlockPos pos, BlockState state) {
		super(AutomationContent.DEPLOYER_ENTITY, pos, state);
	}

	void deploy(ServerLevel level, Direction facing) {
		FakePlayer player = Protection.player(level, this);
		Vec3 eye = Vec3.atCenterOf(worldPosition).add(facing.getStepX() * 0.51, facing.getStepY() * 0.51, facing.getStepZ() * 0.51);
		float xRot = facing == Direction.UP ? -90 : facing == Direction.DOWN ? 90 : 0;
		float yRot = facing.getAxis().isHorizontal() ? facing.toYRot() : 0;
		player.snapTo(eye.x, eye.y - player.getEyeHeight(), eye.z, yRot, xRot);
		player.setYHeadRot(yRot);
		player.getInventory().clearContent();
		BlockPos front = worldPosition.relative(facing);
		for (int slot = 0; slot < SLOTS; slot++) {
			ItemStack stack = items.get(slot);
			if (stack.isEmpty()) {
				continue;
			}
			player.setItemInHand(InteractionHand.MAIN_HAND, stack);
			boolean acted = use(level, player, stack, front, facing);
			items.set(slot, player.getMainHandItem());
			player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			returnLeftovers(level, player, facing);
			if (acted) {
				break;
			}
		}
		setChanged();
	}

	private boolean use(ServerLevel level, FakePlayer player, ItemStack stack, BlockPos front, Direction facing) {
		for (Entity entity : level.getEntities(player, new AABB(front), Entity::isAlive)) {
			InteractionResult asked = UseEntityCallback.EVENT.invoker().interact(player, level, InteractionHand.MAIN_HAND, entity, null);
			if (asked != InteractionResult.PASS) {
				return asked.consumesAction();
			}
			if (player.interactOn(entity, InteractionHand.MAIN_HAND, Vec3.ZERO).consumesAction()) {
				return true;
			}
		}
		BlockPos target = level.getBlockState(front).isAir() ? front.relative(facing) : front;
		if (!Protection.mayTouch(level, this, target) || !Protection.mayTouch(level, this, front)) {
			return false;
		}
		Direction face = facing.getOpposite();
		Vec3 hit = Vec3.atCenterOf(target).add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
		InteractionResult result = player.gameMode.useItemOn(player, level, stack, InteractionHand.MAIN_HAND,
			new BlockHitResult(hit, face, target, false));
		if (result.consumesAction()) {
			return true;
		}
		return player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND).consumesAction();
	}

	/** Items the use put into the fake player's inventory (milk buckets, bowls) go back into the slots or out the back. */
	private void returnLeftovers(ServerLevel level, FakePlayer player, Direction facing) {
		Inventory inventory = player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.removeItemNoUpdate(i);
			if (stack.isEmpty()) {
				continue;
			}
			for (int slot = 0; slot < SLOTS && !stack.isEmpty(); slot++) {
				ItemStack held = items.get(slot);
				if (held.isEmpty()) {
					items.set(slot, stack);
					stack = ItemStack.EMPTY;
				} else if (ItemStack.isSameItemSameComponents(held, stack)) {
					int moved = Math.min(stack.getCount(), held.getMaxStackSize() - held.getCount());
					held.grow(moved);
					stack.shrink(moved);
				}
			}
			if (!stack.isEmpty()) {
				Output.toBack(level, worldPosition, facing, stack);
			}
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
		ContainerHelper.loadAllItems(input, items);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		ContainerHelper.saveAllItems(output, items);
	}

	@Override
	protected Component getDefaultName() {
		return Component.translatable(getBlockState().getBlock().getDescriptionId());
	}

	@Override
	protected NonNullList<ItemStack> getItems() {
		return items;
	}

	@Override
	protected void setItems(NonNullList<ItemStack> items) {
		this.items = items;
	}

	@Override
	protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
		return new DispenserMenu(containerId, inventory, this);
	}

	@Override
	public int getContainerSize() {
		return SLOTS;
	}
}

package dev.hemicraft.logistics.terminal;

import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.ChatFormatting;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import dev.hemicraft.logistics.crafting.AutoCrafterBlockEntity;
import java.util.Deque;
import java.util.ArrayDeque;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Holds only the crafting grid, which pipes and hoppers do not reach. */
public final class TerminalBlockEntity extends BlockEntity implements MenuProvider {
	public static final String MESSAGE = "message.hemicraft.terminal.";
	private static final int MOST_JOBS = 256;

	public final SimpleContainer grid = new SimpleContainer(TerminalMenu.GRID) {
		@Override
		public void setChanged() {
			super.setChanged();
			TerminalBlockEntity.this.setChanged();
		}
	};

	/** Crafts on request still to do, in order (ADR-0069). */
	private final Deque<CraftingPlan.Step> jobs = new ArrayDeque<>();
	private int wait;
	private int stalled;

	public TerminalBlockEntity(BlockPos pos, BlockState state) {
		super(TerminalContent.TERMINAL_ENTITY, pos, state);
	}

	@Override
	public Component getDisplayName() {
		return getBlockState().getBlock().getName();
	}

	@Override
	public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
		return new TerminalMenu(containerId, inventory, this);
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);
		if (level != null) {
			Containers.dropContents(level, pos, grid);
		}
	}

	/** Plans {@code amount} more of an item and queues the crafts; tells the player what is missing. */
	void request(Player player, TerminalNetwork network, ItemVariant wanted, long amount) {
		if (!(level instanceof ServerLevel server)) {
			return;
		}
		CraftingPlan plan = CraftingPlan.of(server, network, wanted, amount);
		if (!plan.possible()) {
			MutableComponent list = Component.empty();
			plan.missing.entrySet().stream().limit(4).forEach(entry -> {
				if (!list.getSiblings().isEmpty()) {
					list.append(", ");
				}
				list.append(entry.getValue() + " ").append(entry.getKey().toStack().getHoverName());
			});
			player.sendOverlayMessage(Component.translatable(MESSAGE + "missing", list).withStyle(ChatFormatting.RED));
			return;
		}
		if (jobs.size() + plan.steps.size() > MOST_JOBS) {
			player.sendOverlayMessage(Component.translatable(MESSAGE + "busy").withStyle(ChatFormatting.RED));
			return;
		}
		jobs.addAll(plan.steps);
		setChanged();
		player.sendOverlayMessage(Component.translatable(MESSAGE + "crafting", amount, wanted.toStack().getHoverName()));
	}

	public int jobs() {
		return jobs.stream().mapToInt(CraftingPlan.Step::times).sum();
	}

	/** One craft at a time, as fast as the crafter of the step works; a step that cannot go on for a minute is given up. */
	static void tick(Level level, BlockPos pos, BlockState state, TerminalBlockEntity terminal) {
		if (!(level instanceof ServerLevel server) || terminal.jobs.isEmpty() || --terminal.wait > 0) {
			return;
		}
		CraftingPlan.Step step = terminal.jobs.peekFirst();
		if (!(server.getBlockEntity(step.crafter()) instanceof AutoCrafterBlockEntity crafter)) {
			terminal.jobs.clear();
			terminal.setChanged();
			return;
		}
		TerminalNetwork network = new TerminalNetwork(server, terminal);
		boolean done = crafter.craftOnRequest(server, network::takeAll, stack -> {
			int put = network.put(ItemVariant.of(stack), stack.getCount());
			if (put < stack.getCount()) {
				Containers.dropItemStack(server, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, stack.copyWithCount(stack.getCount() - put));
			}
		});
		if (done) {
			terminal.stalled = 0;
			terminal.wait = crafter.craftTime();
			terminal.jobs.removeFirst();
			if (step.times() > 1) {
				terminal.jobs.addFirst(new CraftingPlan.Step(step.crafter(), step.times() - 1));
			}
		} else {
			terminal.wait = 10;
			if (++terminal.stalled > 120) {
				terminal.jobs.clear();
				terminal.stalled = 0;
			}
		}
		terminal.setChanged();
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		jobs.clear();
		int[] saved = input.getIntArray("jobs").orElse(new int[0]);
		for (int i = 0; i + 3 < saved.length; i += 4) {
			jobs.add(new CraftingPlan.Step(new BlockPos(saved[i], saved[i + 1], saved[i + 2]), saved[i + 3]));
		}
		grid.getItems().clear();
		ContainerHelper.loadAllItems(input, grid.getItems());
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		if (!jobs.isEmpty()) {
			int[] saved = new int[jobs.size() * 4];
			int i = 0;
			for (CraftingPlan.Step step : jobs) {
				saved[i++] = step.crafter().getX();
				saved[i++] = step.crafter().getY();
				saved[i++] = step.crafter().getZ();
				saved[i++] = step.times();
			}
			output.putIntArray("jobs", saved);
		}
		ContainerHelper.saveAllItems(output, grid.getItems());
	}
}

package dev.hemicraft.processing.plant;

import dev.hemicraft.core.Protection;
import dev.hemicraft.machine.HorizontalMachineBlock;
import dev.hemicraft.machine.MachineBlockEntity;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Front of the plant. Using it while the plant is incomplete builds the walls from what the player carries. */
public final class PlantBlock extends HorizontalMachineBlock {
	public static final String NO_CORE = "message.hemicraft.plant.no_core";
	public static final String MISSING = "message.hemicraft.plant.missing";
	public static final String COMPLETE = "message.hemicraft.plant.complete";

	public PlantBlock(Supplier<? extends BlockEntityType<? extends MachineBlockEntity>> type,
			BiFunction<BlockPos, BlockState, ? extends MachineBlockEntity> factory, Properties properties) {
		super(type, factory, properties);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(level instanceof ServerLevel server) || !(level.getBlockEntity(pos) instanceof PlantBlockEntity plant)) {
			return InteractionResult.SUCCESS;
		}
		if (plant.check(server)) {
			return super.useWithoutItem(state, level, pos, player, hit);
		}
		BlockPos middle = plant.middle();
		if (!(level.getBlockEntity(middle) instanceof dev.hemicraft.machine.ProcessingMachineBlockEntity core) || !core.oneInput()) {
			player.sendOverlayMessage(Component.translatable(NO_CORE).withStyle(ChatFormatting.RED));
			mark(server, middle);
			return InteractionResult.SUCCESS;
		}
		PlantHull.missing(level, pos, middle).forEach((at, part) -> build(server, plant, player, at, part));
		Map<BlockPos, PlantHull.Part> missing = PlantHull.missing(level, pos, middle);
		if (missing.isEmpty()) {
			plant.check(server);
			player.sendOverlayMessage(Component.translatable(COMPLETE).withStyle(ChatFormatting.GREEN));
			return InteractionResult.SUCCESS;
		}
		missing.keySet().forEach(at -> mark(server, at));
		Block first = missing.values().iterator().next().block();
		long same = missing.values().stream().filter(part -> part.block() == first).count();
		player.sendOverlayMessage(Component.translatable(MISSING, same, first.getName()).withStyle(ChatFormatting.RED));
		return InteractionResult.SUCCESS;
	}

	private static void build(ServerLevel level, PlantBlockEntity plant, Player player, BlockPos pos, PlantHull.Part part) {
		if (!level.getBlockState(pos).canBeReplaced() || !Protection.mayChange(level, plant, pos)) {
			return;
		}
		Inventory inventory = player.getInventory();
		ItemStack chosen = ItemStack.EMPTY;
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);
			if (stack.getItem() instanceof BlockItem item && part.fits.test(item.getBlock().defaultBlockState())
					&& (chosen.isEmpty() || item.getBlock() == PlantContent.PORT)) {
				chosen = stack;
			}
		}
		if (!chosen.isEmpty()) {
			BlockState wall = ((BlockItem) chosen.getItem()).getBlock().defaultBlockState();
			level.setBlockAndUpdate(pos, wall);
			wall.getSounds(level).placeSound().ifPresent(event -> level.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5,
				pos.getZ() + 0.5, event, SoundSource.BLOCKS, 0.4F, 1.0F));
			chosen.consume(1, player);
		}
	}

	private static void mark(ServerLevel level, BlockPos pos) {
		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0);
	}

	/** Smoke above the working plant. */
	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (state.getValue(ACTIVE)) {
			BlockPos roof = pos.relative(state.getValue(FACING).getOpposite()).above(2);
			for (int i = 0; i < 2; i++) {
				level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, roof.getX() + random.nextDouble(), roof.getY() + 0.1, roof.getZ() + random.nextDouble(), 0, 0.04, 0);
			}
		}
	}
}

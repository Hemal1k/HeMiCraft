package dev.hemicraft.energy.generator;

import dev.hemicraft.HeMiCraft;
import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.machine.MachineBlock;
import dev.hemicraft.machine.MachineBlockEntity;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** The creative generator has no screen; using it switches the output tier. */
public class CreativeGeneratorBlock extends MachineBlock {
	public static final String TIER_MESSAGE = "message." + HeMiCraft.MOD_ID + ".creative_generator.tier";

	public CreativeGeneratorBlock(Supplier<? extends BlockEntityType<? extends MachineBlockEntity>> type,
			BiFunction<BlockPos, BlockState, ? extends MachineBlockEntity> factory, Properties properties) {
		super(type, factory, properties);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide() && level.getBlockEntity(pos) instanceof CreativeGeneratorBlockEntity generator) {
			EnergyTier tier = generator.cycleTier();
			player.sendOverlayMessage(Component.translatable(TIER_MESSAGE, tier.name(), tier.packet()));
		}
		return InteractionResult.SUCCESS;
	}
}

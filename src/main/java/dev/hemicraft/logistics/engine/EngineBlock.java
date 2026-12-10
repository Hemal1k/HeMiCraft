package dev.hemicraft.logistics.engine;

import dev.hemicraft.machine.DirectionalMachineBlock;
import dev.hemicraft.machine.MachineBlockEntity;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** An engine: outputs EU on its front face; {@link #STAGE} shows the heat (blue, green, yellow, red). */
public class EngineBlock extends DirectionalMachineBlock {
	public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 3);

	public EngineBlock(Supplier<? extends BlockEntityType<? extends MachineBlockEntity>> type,
			BiFunction<BlockPos, BlockState, ? extends MachineBlockEntity> factory, Properties properties) {
		super(type, factory, properties);
		registerDefaultState(defaultBlockState().setValue(STAGE, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(STAGE);
	}
}

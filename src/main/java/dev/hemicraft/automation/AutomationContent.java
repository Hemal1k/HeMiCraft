package dev.hemicraft.automation;

import dev.hemicraft.HeMiCraft;
import dev.hemicraft.core.registry.Reg;
import dev.hemicraft.core.registry.Tab;
import dev.hemicraft.machine.Machines;
import dev.hemicraft.machine.DirectionalMachineBlock;
import dev.hemicraft.machine.MachineLayout;
import dev.hemicraft.machine.MachineMenu;
import java.util.List;
import java.util.Set;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** Phase 8 content: redstone driven automation blocks (ADR-0017), pipe gate (ADR-0018), frames (ADR-0019). */
public final class AutomationContent {
	public static final BlockBreakerBlock BLOCK_BREAKER = Reg.block("block_breaker", BlockBreakerBlock::new, Machines.properties(),
		"Block Breaker", Reg.BlockModel.CUSTOM, Tab.MACHINES);
	public static final DeployerBlock DEPLOYER = Reg.block("deployer", DeployerBlock::new, Machines.properties(),
		"Deployer", Reg.BlockModel.CUSTOM, Tab.MACHINES);
	public static final BlockEntityType<BlockBreakerBlockEntity> BLOCK_BREAKER_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
		HeMiCraft.id("block_breaker"), new BlockEntityType<>(BlockBreakerBlockEntity::new, Set.<Block>of(BLOCK_BREAKER)));
	public static final BlockEntityType<DeployerBlockEntity> DEPLOYER_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
		HeMiCraft.id("deployer"), new BlockEntityType<>(DeployerBlockEntity::new, Set.<Block>of(DEPLOYER)));

	public static final net.minecraft.world.item.Item PIPE_GATE = Reg.item("pipe_gate", "Pipe Gate",
		Reg.ItemModel.FLAT, Tab.LOGISTICS);

	public static final MotionFrameBlock MOTION_FRAME = Reg.block("motion_frame", MotionFrameBlock::new,
		BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.0F).sound(BlockSoundSets.WOOD).noOcclusion()
			.isViewBlocking((state, level, pos, box) -> false).isSuffocating(MotionFrameBlock::never)
			.isRedstoneConductor(MotionFrameBlock::never),
		"Motion Frame", Reg.BlockModel.CUBE, Tab.MACHINES);
	public static final MachineLayout FRAME_MOTOR_LAYOUT = new MachineLayout(List.of(), MachineLayout.at(80, 17), null, null,
		MachineLayout.Info.NONE);
	public static final MenuType<MachineMenu> FRAME_MOTOR_MENU = Machines.menu("frame_motor", FRAME_MOTOR_LAYOUT);
	public static final Machines.Entry<FrameMotorBlockEntity> FRAME_MOTOR = Machines.register("frame_motor",
		"Frame Motor", DirectionalMachineBlock::new, FrameMotorBlockEntity::new, Machines.properties(),
		Tab.MACHINES, null);

	private AutomationContent() {
	}

	public static void init() {
	}
}

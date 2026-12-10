package dev.hemicraft.gametest;

import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.Direction;
import dev.hemicraft.machine.HorizontalMachineBlock;
import dev.hemicraft.machine.MachineLayout;
import dev.hemicraft.machine.MachineSides;
import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.energy.EnergyContent;
import dev.hemicraft.energy.cable.CableType;
import dev.hemicraft.energy.generator.CreativeGeneratorBlockEntity;
import dev.hemicraft.machine.MachineBlockEntity;
import dev.hemicraft.machine.ProcessingMachineBlockEntity;
import dev.hemicraft.machine.UpgradeItem;
import dev.hemicraft.materials.Materials;
import dev.hemicraft.processing.InductionFurnaceBlockEntity;
import dev.hemicraft.processing.CanningMachineBlockEntity;
import dev.hemicraft.processing.ProcessingContent;
import dev.hemicraft.processing.RecipeMachineBlockEntity;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

/** Phase 5: processing machines, recipes, upgrades, redstone control and logistics. */
public final class MachineGameTest {
	private static final BlockPos GENERATOR = new BlockPos(1, 1, 1);
	private static final BlockPos MACHINE = new BlockPos(1, 1, 3);

	/** Creative generator, one tin cable, then the machine. */
	private static <T extends MachineBlockEntity> T powered(GameTestHelper helper, Block machine, Class<T> type) {
		helper.setBlock(GENERATOR, EnergyContent.CREATIVE_GENERATOR.block());
		helper.getBlockEntity(GENERATOR, CreativeGeneratorBlockEntity.class).setTier(EnergyTier.LV);
		helper.setBlock(new BlockPos(1, 1, 2), EnergyContent.CABLES.get(CableType.TIN));
		helper.setBlock(MACHINE, machine);
		return helper.getBlockEntity(MACHINE, type);
	}

	/** Ore processing (ADR-0069): water from the source next to it, crushed tin washed into purified ore and two tiny piles. */
	@GameTest(maxTicks = 700)
	public void washingPlantWashesOre(GameTestHelper helper) {
		RecipeMachineBlockEntity plant = powered(helper, ProcessingContent.ORE_WASHING_PLANT.block(), RecipeMachineBlockEntity.class);
		helper.setBlock(MACHINE.above(), net.minecraft.world.level.block.Blocks.WATER);
		plant.setItem(ProcessingContent.INPUT_SLOT, new ItemStack(Materials.TIN.crushed));
		helper.succeedWhen(() -> {
			helper.assertTrue(plant.getItem(ProcessingContent.OUTPUT_SLOT).is(Materials.TIN.purified), Component.literal("purified tin"));
			helper.assertValueEqual(plant.getItem(ProcessingContent.OUTPUT_SLOT + 1).getCount(), 2, Component.literal("tiny piles"));
		});
	}

	/** The centrifuge gives the dust and a tiny pile of the metal found with tin, iron. */
	@GameTest(maxTicks = 700)
	public void centrifugeSeparatesOre(GameTestHelper helper) {
		helper.setBlock(MACHINE, ProcessingContent.THERMAL_CENTRIFUGE.block());
		RecipeMachineBlockEntity centrifuge = helper.getBlockEntity(MACHINE, RecipeMachineBlockEntity.class);
		centrifuge.energy().setStored(24_000);
		centrifuge.setItem(ProcessingContent.INPUT_SLOT, new ItemStack(Materials.TIN.purified));
		helper.succeedWhen(() -> {
			helper.assertTrue(centrifuge.getItem(ProcessingContent.OUTPUT_SLOT).is(Materials.TIN.dust), Component.literal("tin dust"));
			helper.assertTrue(centrifuge.getItem(ProcessingContent.OUTPUT_SLOT + 1).is(Materials.IRON.tinyDust), Component.literal("tiny iron"));
		});
	}

	@GameTest(maxTicks = 400)
	public void maceratorDoublesOre(GameTestHelper helper) {
		RecipeMachineBlockEntity macerator = powered(helper, ProcessingContent.macerator().block(), RecipeMachineBlockEntity.class);
		macerator.setItem(ProcessingContent.INPUT_SLOT, new ItemStack(Materials.TIN.raw));
		helper.succeedWhen(() -> {
			ItemStack out = macerator.getItem(ProcessingContent.OUTPUT_SLOT);
			helper.assertTrue(out.is(Materials.TIN.crushed) && out.getCount() == 2,
				Component.literal("macerator should turn raw tin into 2 crushed tin ore, has " + out));
			helper.assertTrue(macerator.getItem(ProcessingContent.INPUT_SLOT).isEmpty(), Component.literal("input should be used up"));
		});
	}

	@GameTest(maxTicks = 400)
	public void extractorMakesRubber(GameTestHelper helper) {
		RecipeMachineBlockEntity extractor = powered(helper, ProcessingContent.extractor().block(), RecipeMachineBlockEntity.class);
		extractor.setItem(ProcessingContent.INPUT_SLOT, new ItemStack(Materials.RESIN));
		helper.succeedWhen(() -> helper.assertValueEqual(extractor.getItem(ProcessingContent.OUTPUT_SLOT).getCount(), 3, "rubber from resin"));
	}

	@GameTest(maxTicks = 200)
	public void overclockersSpeedUpWork(GameTestHelper helper) {
		RecipeMachineBlockEntity compressor = powered(helper, ProcessingContent.compressor().block(), RecipeMachineBlockEntity.class);
		compressor.setItem(ProcessingContent.UPGRADE_SLOTS[0], new ItemStack(ProcessingContent.upgrade(UpgradeItem.Type.OVERCLOCKER), 2));
		compressor.setItem(ProcessingContent.INPUT_SLOT, new ItemStack(Items.SNOW_BLOCK));
		helper.startSequence()
			.thenExecuteAfter(1, () -> {
				helper.assertValueEqual(compressor.time(), 147, "time with two overclockers (300 × 0.7²)");
				helper.assertValueEqual(compressor.energyPerTick(), 10L, "EU/t with two overclockers");
			})
			// Without upgrades this would take 300 ticks, longer than the test allows.
			.thenWaitUntil(() -> helper.assertTrue(compressor.getItem(ProcessingContent.OUTPUT_SLOT).is(Items.ICE),
				Component.literal("ice should come out")))
			.thenSucceed();
	}

	@GameTest(maxTicks = 300)
	public void electricFurnaceSmelts(GameTestHelper helper) {
		ProcessingMachineBlockEntity furnace = powered(helper, ProcessingContent.ELECTRIC_FURNACE.block(), ProcessingMachineBlockEntity.class);
		furnace.setItem(ProcessingContent.INPUT_SLOT, new ItemStack(Items.RAW_IRON));
		helper.succeedWhen(() -> helper.assertTrue(furnace.getItem(ProcessingContent.OUTPUT_SLOT).is(Items.IRON_INGOT),
			Component.literal("raw iron should smelt to an iron ingot")));
	}

	@GameTest(maxTicks = 200)
	public void recyclerConsumesItems(GameTestHelper helper) {
		ProcessingMachineBlockEntity recycler = powered(helper, ProcessingContent.RECYCLER.block(), ProcessingMachineBlockEntity.class);
		recycler.setItem(ProcessingContent.INPUT_SLOT, new ItemStack(Items.DIRT, 2));
		helper.succeedWhen(() -> {
			helper.assertTrue(recycler.getItem(ProcessingContent.INPUT_SLOT).isEmpty(), Component.literal("dirt should be recycled"));
			ItemStack out = recycler.getItem(ProcessingContent.OUTPUT_SLOT);
			helper.assertTrue(out.isEmpty() || out.is(ProcessingContent.SCRAP), Component.literal("only scrap may come out, got " + out));
		});
	}

	@GameTest(maxTicks = 300)
	public void canningMachinePacksFood(GameTestHelper helper) {
		ProcessingMachineBlockEntity canner = powered(helper, ProcessingContent.CANNING_MACHINE.block(), ProcessingMachineBlockEntity.class);
		helper.assertValueEqual(CanningMachineBlockEntity.cans(new ItemStack(Items.COOKED_BEEF)), 4, "cans per steak");
		helper.assertValueEqual(CanningMachineBlockEntity.cans(new ItemStack(Items.GOLDEN_APPLE)), 0, "golden apples are refused");
		helper.assertValueEqual(CanningMachineBlockEntity.cans(new ItemStack(Items.MUSHROOM_STEW)), 0, "bowl food is refused");
		helper.assertValueEqual(CanningMachineBlockEntity.cans(new ItemStack(Items.COD_BUCKET)), 0, "the bucket would be lost");
		canner.setItem(CanningMachineBlockEntity.FOOD_SLOT, new ItemStack(Items.COOKED_BEEF));
		canner.setItem(CanningMachineBlockEntity.CAN_SLOT, new ItemStack(ProcessingContent.TIN_CAN, 5));
		helper.succeedWhen(() -> {
			helper.assertTrue(canner.getItem(CanningMachineBlockEntity.FOOD_SLOT).isEmpty(), Component.literal("steak should be used"));
			helper.assertValueEqual(canner.getItem(CanningMachineBlockEntity.CAN_SLOT).getCount(), 1, "cans left");
			ItemStack out = canner.getItem(CanningMachineBlockEntity.OUTPUT_SLOT);
			helper.assertTrue(out.is(ProcessingContent.FILLED_TIN_CAN) && out.getCount() == 4, Component.literal("four filled cans, got " + out));
		});
	}

	@GameTest(maxTicks = 100)
	public void redstoneModeStopsWork(GameTestHelper helper) {
		RecipeMachineBlockEntity macerator = powered(helper, ProcessingContent.macerator().block(), RecipeMachineBlockEntity.class);
		macerator.onButton(null, MachineBlockEntity.BUTTON_REDSTONE);
		helper.assertValueEqual(macerator.redstoneMode(), ProcessingMachineBlockEntity.RedstoneMode.HIGH, "mode after one press");
		macerator.setItem(ProcessingContent.INPUT_SLOT, new ItemStack(Items.COBBLESTONE));
		helper.startSequence()
			.thenExecuteAfter(40, () -> helper.assertValueEqual(macerator.comparatorLevel(), 1, "no progress without a signal"))
			.thenExecute(() -> helper.setBlock(new BlockPos(2, 1, 3), Blocks.REDSTONE_BLOCK))
			.thenWaitUntil(() -> helper.assertTrue(macerator.comparatorLevel() > 1, Component.literal("works with a signal")))
			.thenSucceed();
	}

	@GameTest
	public void sidesAndSettingsCard(GameTestHelper helper) {
		BlockPos first = new BlockPos(1, 1, 1);
		BlockPos second = new BlockPos(4, 1, 1);
		BlockState machine = ProcessingContent.macerator().block().defaultBlockState();
		helper.setBlock(first, machine.setValue(HorizontalMachineBlock.FACING, Direction.NORTH));
		helper.setBlock(second, machine.setValue(HorizontalMachineBlock.FACING, Direction.EAST));
		MachineBlockEntity macerator = helper.getBlockEntity(first, MachineBlockEntity.class);
		int sides = MachineSides.set(0, MachineSides.Side.BACK, MachineSides.Mode.OUTPUT);
		macerator.setSides(MachineSides.set(sides, MachineSides.Side.LEFT, MachineSides.Mode.INPUT));
		ItemStack ore = new ItemStack(Items.IRON_ORE);
		int output = 0;
		while (macerator.layout().slots().get(output).kind() != MachineLayout.SlotKind.OUTPUT) {
			output++;
		}
		int input = 0;
		while (macerator.layout().slots().get(input).kind() != MachineLayout.SlotKind.INPUT) {
			input++;
		}
		helper.assertFalse(macerator.canPlaceItemThroughFace(input, ore, Direction.SOUTH), "no input at the back");
		helper.assertTrue(macerator.canTakeItemThroughFace(output, ore, Direction.SOUTH), "output at the back");
		helper.assertTrue(macerator.canPlaceItemThroughFace(input, ore, Direction.EAST), "input at the left");
		helper.assertFalse(macerator.canTakeItemThroughFace(output, ore, Direction.EAST), "no output at the left");

		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ProcessingContent.SETTINGS_CARD));
		player.setShiftKeyDown(true);
		card(helper, player, first);
		player.setShiftKeyDown(false);
		card(helper, player, second);
		MachineBlockEntity copy = helper.getBlockEntity(second, MachineBlockEntity.class);
		helper.assertValueEqual(copy.sides(), macerator.sides(), "copied sides");
		helper.assertFalse(copy.canPlaceItemThroughFace(input, ore, Direction.WEST), "the sides turn with the machine");
		helper.succeed();
	}

	private static void card(GameTestHelper helper, Player player, BlockPos pos) {
		BlockPos at = helper.absolutePos(pos);
		player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false)));
	}

	@GameTest(maxTicks = 400)
	public void ejectorPushesOutputs(GameTestHelper helper) {
		RecipeMachineBlockEntity macerator = powered(helper, ProcessingContent.macerator().block(), RecipeMachineBlockEntity.class);
		BlockPos chestPos = new BlockPos(1, 2, 3);
		helper.setBlock(chestPos, Blocks.CHEST);
		macerator.setItem(ProcessingContent.UPGRADE_SLOTS[0], new ItemStack(ProcessingContent.upgrade(UpgradeItem.Type.EJECTOR)));
		macerator.setItem(ProcessingContent.UPGRADE_SLOTS[1], new ItemStack(ProcessingContent.upgrade(UpgradeItem.Type.OVERCLOCKER), 2));
		macerator.setItem(ProcessingContent.INPUT_SLOT, new ItemStack(Items.GRAVEL));
		ChestBlockEntity chest = helper.getBlockEntity(chestPos, ChestBlockEntity.class);
		helper.succeedWhen(() -> {
			helper.assertTrue(chest.getItem(0).is(Items.FLINT), Component.literal("flint should be ejected into the chest"));
			helper.assertTrue(macerator.getItem(ProcessingContent.OUTPUT_SLOT).isEmpty(), Component.literal("output slot should be empty"));
		});
	}

	@GameTest(maxTicks = 100)
	public void inductionFurnaceHeatsWhilePowered(GameTestHelper helper) {
		helper.setBlock(GENERATOR, EnergyContent.CREATIVE_GENERATOR.block());
		helper.getBlockEntity(GENERATOR, CreativeGeneratorBlockEntity.class).setTier(EnergyTier.MV);
		helper.setBlock(new BlockPos(1, 1, 2), EnergyContent.CABLES.get(CableType.INSULATED_COPPER));
		helper.setBlock(MACHINE, ProcessingContent.INDUCTION_FURNACE.block());
		helper.setBlock(new BlockPos(2, 1, 3), Blocks.REDSTONE_BLOCK);
		InductionFurnaceBlockEntity furnace = helper.getBlockEntity(MACHINE, InductionFurnaceBlockEntity.class);
		helper.succeedWhen(() -> helper.assertTrue(furnace.heat() >= 300,
			Component.literal("a redstone signal should keep the furnace heating, heat " + furnace.heat())));
	}
}

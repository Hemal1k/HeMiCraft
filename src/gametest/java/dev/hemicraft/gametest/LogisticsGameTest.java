package dev.hemicraft.gametest;

import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.energy.EnergyContent;
import dev.hemicraft.energy.cable.CableType;
import dev.hemicraft.energy.generator.CreativeGeneratorBlockEntity;
import dev.hemicraft.logistics.LogisticsContent;
import dev.hemicraft.logistics.pipe.PipeBlockEntity;
import dev.hemicraft.logistics.pipe.PipeType;
import dev.hemicraft.logistics.pipe.TravellingItem;
import dev.hemicraft.logistics.storage.BulkCrateBlockEntity;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import dev.hemicraft.logistics.pipe.FacadeItem;
import dev.hemicraft.logistics.pipe.FacadeRecipe;
import dev.hemicraft.logistics.pipe.PaintbrushItem;
import java.util.List;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;

/** Phase 6: item pipes. */
public final class LogisticsGameTest {
	private static PipeBlockEntity pipe(GameTestHelper helper, BlockPos pos, PipeType type) {
		helper.setBlock(pos, LogisticsContent.ITEM_PIPES.get(type));
		return helper.getBlockEntity(pos, PipeBlockEntity.class);
	}

	private static void send(GameTestHelper helper, PipeBlockEntity pipe, ItemStack stack, Direction from) {
		pipe.receive(helper.getLevel(), new TravellingItem(stack, from, null, 0.0F, PipeType.EXTRACT_SPEED));
	}

	private static void near(GameTestHelper helper, float actual, float expected, String what) {
		helper.assertTrue(Math.abs(actual - expected) < 1.0E-5F, Component.literal(what + ": expected " + expected + ", got " + actual));
	}

	private static ChestBlockEntity chest(GameTestHelper helper, BlockPos pos) {
		helper.setBlock(pos, Blocks.CHEST);
		return helper.getBlockEntity(pos, ChestBlockEntity.class);
	}

	@GameTest(maxTicks = 400)
	public void woodenPipeExtractsWithEnergy(GameTestHelper helper) {
		ChestBlockEntity source = chest(helper, new BlockPos(1, 1, 3));
		source.setItem(0, new ItemStack(Items.COBBLESTONE, 16));
		helper.setBlock(new BlockPos(2, 1, 1), EnergyContent.CREATIVE_GENERATOR.block());
		helper.getBlockEntity(new BlockPos(2, 1, 1), CreativeGeneratorBlockEntity.class).setTier(EnergyTier.LV);
		helper.setBlock(new BlockPos(2, 1, 2), EnergyContent.CABLES.get(CableType.TIN));
		pipe(helper, new BlockPos(2, 1, 3), PipeType.WOODEN);
		pipe(helper, new BlockPos(3, 1, 3), PipeType.COBBLESTONE);
		pipe(helper, new BlockPos(4, 1, 3), PipeType.GOLD);
		ChestBlockEntity target = chest(helper, new BlockPos(5, 1, 3));
		helper.succeedWhen(() -> {
			helper.assertValueEqual(target.countItem(Items.COBBLESTONE), 16, "cobblestone in the target chest");
			helper.assertValueEqual(source.countItem(Items.COBBLESTONE), 0, "cobblestone left in the source chest");
		});
	}

	@GameTest(maxTicks = 200)
	public void bulkCrateHoldsOneKind(GameTestHelper helper) {
		PipeBlockEntity pipe = pipe(helper, new BlockPos(2, 1, 1), PipeType.COBBLESTONE);
		BlockPos pos = new BlockPos(3, 1, 1);
		helper.setBlock(pos, LogisticsContent.BULK_CRATE);
		BulkCrateBlockEntity crate = helper.getBlockEntity(pos, BulkCrateBlockEntity.class);
		try (Transaction transaction = Transaction.openOuter()) {
			helper.assertValueEqual(crate.storage.insert(ItemVariant.of(Items.COBBLESTONE), 5000, transaction), 4096L, "64 stacks fit");
			crate.storage.extract(ItemVariant.of(Items.COBBLESTONE), 1000, transaction);
			helper.assertValueEqual(crate.storage.insert(ItemVariant.of(Items.DIRT), 1, transaction), 0L, "only one kind");
			transaction.commit();
		}
		send(helper, pipe, new ItemStack(Items.COBBLESTONE, 4), Direction.WEST);
		helper.succeedWhen(() -> helper.assertValueEqual(crate.storage.amount, 3100L, "cobblestone after the pipe delivered"));
	}

	@GameTest(maxTicks = 300)
	public void hopperFeedsPipe(GameTestHelper helper) {
		helper.setBlock(new BlockPos(1, 2, 1), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.EAST));
		helper.getBlockEntity(new BlockPos(1, 2, 1), HopperBlockEntity.class).setItem(0, new ItemStack(Items.IRON_INGOT, 3));
		pipe(helper, new BlockPos(2, 2, 1), PipeType.COBBLESTONE);
		ChestBlockEntity target = chest(helper, new BlockPos(3, 2, 1));
		helper.succeedWhen(() -> helper.assertValueEqual(target.countItem(Items.IRON_INGOT), 3, "ingots sent by the hopper"));
	}

	/** Only what fits is pulled out; the rest waits in the chest, also behind items that do not fit. */
	@GameTest(maxTicks = 900)
	public void pipesNeverSpill(GameTestHelper helper) {
		ChestBlockEntity source = chest(helper, new BlockPos(1, 1, 3));
		source.setItem(0, new ItemStack(Items.DIRT, 64));
		for (int i = 1; i < 10; i++) {
			source.setItem(i, new ItemStack(Items.COBBLESTONE, 64));
		}
		helper.setBlock(new BlockPos(2, 1, 1), EnergyContent.CREATIVE_GENERATOR.block());
		helper.getBlockEntity(new BlockPos(2, 1, 1), CreativeGeneratorBlockEntity.class).setTier(EnergyTier.LV);
		helper.setBlock(new BlockPos(2, 1, 2), EnergyContent.CABLES.get(CableType.TIN));
		pipe(helper, new BlockPos(2, 1, 3), PipeType.WOODEN);
		PipeBlockEntity middle = pipe(helper, new BlockPos(3, 1, 3), PipeType.COBBLESTONE);
		PipeBlockEntity last = pipe(helper, new BlockPos(4, 1, 3), PipeType.COBBLESTONE);
		ChestBlockEntity target = chest(helper, new BlockPos(5, 1, 3));
		for (int i = 0; i < 27; i++) {
			target.setItem(i, i == 5 ? new ItemStack(Items.COBBLESTONE, 60) : new ItemStack(Items.STONE, 64));
		}
		helper.runAfterDelay(400, () -> {
			helper.assertValueEqual(target.countItem(Items.COBBLESTONE), 64, "cobblestone in the full chest");
			helper.assertValueEqual(source.countItem(Items.COBBLESTONE), 572, "cobblestone waiting");
			helper.assertValueEqual(source.countItem(Items.DIRT), 64, "dirt waiting");
			helper.assertTrue(middle.items().isEmpty() && last.items().isEmpty(), Component.literal("the pipes should be empty"));
			target.setItem(0, ItemStack.EMPTY);
		});
		helper.runAfterDelay(800, () -> {
			helper.assertValueEqual(target.countItem(Items.DIRT), 64, "dirt after a slot became free");
			helper.assertEntityNotPresent(EntityTypes.ITEM);
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 200)
	public void itemsWaitInADeadEnd(GameTestHelper helper) {
		PipeBlockEntity pipe = pipe(helper, new BlockPos(2, 1, 1), PipeType.COBBLESTONE);
		send(helper, pipe, new ItemStack(Items.COBBLESTONE, 4), Direction.WEST);
		helper.runAfterDelay(80, () -> {
			helper.assertValueEqual(pipe.items().size(), 1, "stacks waiting");
			chest(helper, new BlockPos(2, 1, 2));
		});
		helper.runAfterDelay(150, () -> {
			helper.assertValueEqual(helper.getBlockEntity(new BlockPos(2, 1, 2), ChestBlockEntity.class).countItem(Items.COBBLESTONE), 4, "delivered later");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 60)
	public void woodenPipeNeedsEnergy(GameTestHelper helper) {
		ChestBlockEntity source = chest(helper, new BlockPos(1, 1, 1));
		source.setItem(0, new ItemStack(Items.COBBLESTONE, 16));
		pipe(helper, new BlockPos(2, 1, 1), PipeType.WOODEN);
		helper.runAfterDelay(50, () -> {
			helper.assertValueEqual(source.countItem(Items.COBBLESTONE), 16, "nothing extracted without EU");
			helper.succeed();
		});
	}

	@GameTest
	public void pipeConnections(GameTestHelper helper) {
		pipe(helper, new BlockPos(1, 1, 1), PipeType.COBBLESTONE);
		pipe(helper, new BlockPos(2, 1, 1), PipeType.STONE);
		pipe(helper, new BlockPos(1, 1, 2), PipeType.COBBLESTONE);
		pipe(helper, new BlockPos(3, 1, 1), PipeType.SANDSTONE);
		chest(helper, new BlockPos(3, 1, 2));
		pipe(helper, new BlockPos(1, 1, 3), PipeType.WOODEN);
		pipe(helper, new BlockPos(1, 1, 4), PipeType.EMERALD);
		helper.assertBlockProperty(new BlockPos(1, 1, 1), PipeBlock.EAST, false);
		helper.assertBlockProperty(new BlockPos(1, 1, 1), PipeBlock.SOUTH, true);
		helper.assertBlockProperty(new BlockPos(2, 1, 1), PipeBlock.EAST, true);
		helper.assertBlockProperty(new BlockPos(3, 1, 1), PipeBlock.SOUTH, false);
		helper.assertBlockProperty(new BlockPos(1, 1, 3), PipeBlock.NORTH, true);
		helper.assertBlockProperty(new BlockPos(1, 1, 3), PipeBlock.SOUTH, false);
		helper.succeed();
	}

	@GameTest
	public void pipeSpeeds(GameTestHelper helper) {
		near(helper, PipeType.Speed.GOLD.apply(0.03F), 0.1F, "gold pipe accelerates by 0.07");
		near(helper, PipeType.Speed.GOLD.apply(0.24F), 0.25F, "gold pipe caps at 0.25");
		near(helper, PipeType.Speed.NORMAL.apply(0.25F), 0.242F, "other pipes slow down by 0.008");
		near(helper, PipeType.Speed.NORMAL.apply(0.035F), 0.03F, "down to 0.03");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void voidPipeDestroysItems(GameTestHelper helper) {
		PipeBlockEntity pipe = pipe(helper, new BlockPos(1, 1, 1), PipeType.VOID);
		send(helper, pipe, new ItemStack(Items.DIAMOND, 5), Direction.WEST);
		helper.succeedWhen(() -> {
			helper.assertTrue(pipe.items().isEmpty(), Component.literal("void pipe should be empty"));
			helper.assertEntityNotPresent(EntityTypes.ITEM);
		});
	}

	@GameTest(maxTicks = 200)
	public void ironPipeUsesOneOutput(GameTestHelper helper) {
		ChestBlockEntity west = chest(helper, new BlockPos(1, 1, 2));
		PipeBlockEntity pipe = pipe(helper, new BlockPos(2, 1, 2), PipeType.IRON);
		ChestBlockEntity east = chest(helper, new BlockPos(3, 1, 2));
		while (pipe.output() != Direction.EAST) {
			pipe.cycleOutput();
		}
		for (int i = 0; i < 4; i++) {
			send(helper, pipe, new ItemStack(Items.IRON_INGOT), Direction.NORTH);
		}
		helper.succeedWhen(() -> {
			helper.assertValueEqual(east.countItem(Items.IRON_INGOT), 4, "ingots in the output chest");
			helper.assertValueEqual(west.countItem(Items.IRON_INGOT), 0, "ingots in the other chest");
		});
	}

	@GameTest(maxTicks = 200)
	public void diamondPipeSorts(GameTestHelper helper) {
		ChestBlockEntity west = chest(helper, new BlockPos(1, 1, 2));
		PipeBlockEntity pipe = pipe(helper, new BlockPos(2, 1, 2), PipeType.DIAMOND);
		ChestBlockEntity east = chest(helper, new BlockPos(3, 1, 2));
		pipe.filter().setItem(Direction.EAST.get3DDataValue() * 9, new ItemStack(Items.DIRT));
		for (int i = 0; i < 3; i++) {
			send(helper, pipe, new ItemStack(Items.DIRT), Direction.NORTH);
			send(helper, pipe, new ItemStack(Items.STONE), Direction.NORTH);
		}
		helper.succeedWhen(() -> {
			helper.assertValueEqual(east.countItem(Items.DIRT), 3, "dirt goes to the side that lists it");
			helper.assertValueEqual(west.countItem(Items.STONE), 3, "stone goes to the side with an empty row");
			helper.assertValueEqual(east.countItem(Items.STONE) + west.countItem(Items.DIRT), 0, "nothing goes the wrong way");
		});
	}

	@GameTest(maxTicks = 200)
	public void obsidianPipePicksUpItems(GameTestHelper helper) {
		pipe(helper, new BlockPos(1, 1, 1), PipeType.OBSIDIAN);
		ChestBlockEntity chest = chest(helper, new BlockPos(2, 1, 1));
		helper.spawnItem(Items.EMERALD, new BlockPos(1, 2, 1));
		helper.succeedWhen(() -> helper.assertValueEqual(chest.countItem(Items.EMERALD), 1, "emeralds in the chest"));
	}

	// --- Facades and paintbrush (ADR-0034) ---

	private static BlockHitResult hit(GameTestHelper helper, BlockPos pos, Direction side) {
		return new BlockHitResult(Vec3.atCenterOf(helper.absolutePos(pos)), side, helper.absolutePos(pos), false);
	}

	private static InteractionResult use(GameTestHelper helper, Player player, BlockPos pos, Direction side, ItemStack stack) {
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		return helper.getBlockState(pos).useItemOn(stack, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit(helper, pos, side));
	}

	@GameTest
	public void facadeFitsTakesOffAndDrops(GameTestHelper helper) {
		BlockPos pos = new BlockPos(1, 2, 1);
		PipeBlockEntity pipe = pipe(helper, pos, PipeType.STONE);
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		ItemStack facades = FacadeItem.of(Blocks.STONE_BRICKS, 2);
		helper.assertTrue(use(helper, player, pos, Direction.NORTH, facades).consumesAction(), Component.literal("facade fitted"));
		helper.assertValueEqual(facades.getCount(), 1, "facade used up");
		helper.assertValueEqual(pipe.covers().facade(Direction.NORTH), Blocks.STONE_BRICKS.defaultBlockState(), "north facade");
		VoxelShape shape = helper.getBlockState(pos).getShape(helper.getLevel(), helper.absolutePos(pos));
		helper.assertValueEqual(shape.min(Direction.Axis.Z), 0.0, "plate reaches the north face");
		helper.assertValueEqual(shape.min(Direction.Axis.X), 0.0, "plate covers the whole face");
		use(helper, player, pos, Direction.NORTH, facades);
		helper.assertValueEqual(facades.getCount(), 1, "a side takes one facade");
		// sneak with an empty hand: the facade comes back
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		player.setShiftKeyDown(true);
		helper.getBlockState(pos).useWithoutItem(helper.getLevel(), player, hit(helper, pos, Direction.NORTH));
		helper.assertTrue(pipe.covers().facade(Direction.NORTH) == null, Component.literal("facade taken off"));
		helper.assertTrue(player.getInventory().contains(stack -> stack.is(LogisticsContent.FACADE)), Component.literal("facade returned"));
		helper.assertValueEqual(helper.getBlockState(pos).getShape(helper.getLevel(), helper.absolutePos(pos)).min(Direction.Axis.Z), 0.25,
			"bare pipe shape again");
		// a pipe broken with a facade drops it
		player.setShiftKeyDown(false);
		use(helper, player, pos, Direction.UP, facades);
		helper.destroyBlock(pos);
		helper.assertItemEntityPresent(LogisticsContent.FACADE, pos, 2.0);
		helper.succeed();
	}

	@GameTest
	public void facadeRecipeNeedsPlainFullBlock(GameTestHelper helper) {
		FacadeRecipe recipe = new FacadeRecipe();
		ItemStack pipeItem = new ItemStack(LogisticsContent.ITEM_PIPES.get(PipeType.COBBLESTONE));
		CraftingInput bricks = CraftingInput.of(2, 1, List.of(new ItemStack(Items.BRICKS), pipeItem));
		helper.assertTrue(recipe.matches(bricks, helper.getLevel()), Component.literal("bricks + pipe"));
		ItemStack result = recipe.assemble(bricks);
		helper.assertValueEqual(result.getCount(), FacadeItem.PER_CRAFT, "facades per craft");
		helper.assertValueEqual(FacadeItem.block(result), Blocks.BRICKS, "facade block");
		helper.assertFalse(recipe.matches(CraftingInput.of(2, 1, List.of(new ItemStack(Items.CHEST), pipeItem)), helper.getLevel()),
			Component.literal("no block entities"));
		helper.assertFalse(recipe.matches(CraftingInput.of(2, 1, List.of(new ItemStack(Items.OAK_SLAB), pipeItem)), helper.getLevel()),
			Component.literal("no partial blocks"));
		helper.assertFalse(recipe.matches(CraftingInput.of(1, 1, List.of(new ItemStack(Items.BRICKS))), helper.getLevel()),
			Component.literal("needs the pipe"));
		helper.succeed();
	}

	@GameTest
	public void paintedPipesConnectOnlyToTheirColour(GameTestHelper helper) {
		BlockPos a = new BlockPos(1, 2, 1);
		BlockPos b = a.east();
		BlockPos c = b.east();
		pipe(helper, a, PipeType.STONE);
		pipe(helper, b, PipeType.STONE);
		pipe(helper, c, PipeType.STONE);
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		ItemStack red = PaintbrushItem.colored(DyeColor.RED);
		use(helper, player, a, Direction.UP, red);
		helper.assertValueEqual(red.getDamageValue(), 1, "one stroke used");
		helper.assertBlockProperty(a, PipeBlock.EAST, true); // red next to unpainted
		use(helper, player, b, Direction.UP, PaintbrushItem.colored(DyeColor.BLUE));
		helper.assertBlockProperty(a, PipeBlock.EAST, false);
		helper.assertBlockProperty(b, PipeBlock.WEST, false);
		helper.assertBlockProperty(b, PipeBlock.EAST, true); // blue next to unpainted
		use(helper, player, b, Direction.UP, new ItemStack(LogisticsContent.PAINTBRUSH)); // a clean brush washes it
		helper.assertTrue(helper.getBlockEntity(b, PipeBlockEntity.class).covers().color() == null, Component.literal("paint washed off"));
		helper.assertBlockProperty(a, PipeBlock.EAST, true);
		// the last stroke leaves a clean brush
		ItemStack dry = PaintbrushItem.colored(DyeColor.GREEN);
		dry.setDamageValue(dry.getMaxDamage() - 1);
		use(helper, player, c, Direction.UP, dry);
		helper.assertTrue(PaintbrushItem.color(dry) == null && dry.getDamageValue() == 0, Component.literal("brush ran dry"));
		helper.succeed();
	}
}

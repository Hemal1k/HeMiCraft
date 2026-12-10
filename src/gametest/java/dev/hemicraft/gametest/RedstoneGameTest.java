package dev.hemicraft.gametest;

import dev.hemicraft.energy.EnergyContent;
import dev.hemicraft.energy.storage.StorageBlockEntity;
import dev.hemicraft.energy.storage.StorageTier;
import dev.hemicraft.logistics.LogisticsContent;
import dev.hemicraft.logistics.engine.RedstoneEngineBlockEntity;
import dev.hemicraft.redstone.RedstoneContent;
import dev.hemicraft.redstone.gate.GateKind;
import dev.hemicraft.redstone.lamp.LampBlock;
import dev.hemicraft.redstone.lamp.LightFixtureBlock;
import dev.hemicraft.redstone.part.PartHostBlockEntity;
import dev.hemicraft.redstone.part.PartType;
import dev.hemicraft.redstone.wire.WirePart;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneLampBlock;

/** Phase 7: part host, wires and their redstone behaviour. */
public final class RedstoneGameTest {
	private static final int FLOOR = Direction.DOWN.ordinal();

	private static void wire(GameTestHelper helper, BlockPos pos, int slot, PartType type) {
		helper.assertTrue(PartHostBlockEntity.place(helper.getLevel(), helper.absolutePos(pos), slot, type.create()),
			Component.literal("placed " + type.id() + " at " + pos));
	}

	/** Stone floor at y = 1 from x = 0 to {@code length - 1}, z = 1. */
	private static void floor(GameTestHelper helper, int length) {
		for (int x = 0; x < length; x++) {
			helper.setBlock(new BlockPos(x, 1, 1), Blocks.STONE);
		}
	}

	private static WirePart wireAt(GameTestHelper helper, BlockPos pos, int slot) {
		PartHostBlockEntity host = helper.getBlockEntity(pos, PartHostBlockEntity.class);
		return (WirePart) host.part(slot);
	}

	@GameTest(maxTicks = 100)
	public void redAlloyCarriesSignalToLamp(GameTestHelper helper) {
		floor(helper, 7);
		BlockPos source = new BlockPos(0, 2, 1);
		BlockPos lamp = new BlockPos(6, 2, 1);
		helper.setBlock(lamp, Blocks.REDSTONE_LAMP);
		for (int x = 1; x <= 5; x++) {
			wire(helper, new BlockPos(x, 2, 1), FLOOR, RedstoneContent.RED_ALLOY_WIRE);
		}
		helper.assertBlockProperty(lamp, RedstoneLampBlock.LIT, false);
		helper.setBlock(source, Blocks.REDSTONE_BLOCK);
		helper.runAfterDelay(2, () -> {
			helper.assertBlockProperty(lamp, RedstoneLampBlock.LIT, true);
			helper.assertValueEqual(wireAt(helper, new BlockPos(5, 2, 1), FLOOR).strength(), 251, "signal after five wires");
			helper.setBlock(source, Blocks.AIR);
			helper.runAfterDelay(6, () -> {
				helper.assertBlockProperty(lamp, RedstoneLampBlock.LIT, false);
				helper.assertValueEqual(wireAt(helper, new BlockPos(3, 2, 1), FLOOR).strength(), 0, "signal gone");
				helper.succeed();
			});
		});
	}

	@GameTest(maxTicks = 100)
	public void redAlloyStronglyPowersItsBlock(GameTestHelper helper) {
		helper.setBlock(new BlockPos(2, 2, 1), Blocks.STONE);
		helper.setBlock(new BlockPos(2, 1, 1), Blocks.REDSTONE_LAMP);
		helper.setBlock(new BlockPos(1, 3, 1), Blocks.STONE);
		wire(helper, new BlockPos(2, 3, 1), FLOOR, RedstoneContent.RED_ALLOY_WIRE);
		helper.setBlock(new BlockPos(3, 3, 1), Blocks.REDSTONE_BLOCK);
		helper.succeedWhen(() -> helper.assertBlockProperty(new BlockPos(2, 1, 1), RedstoneLampBlock.LIT, true));
	}

	@GameTest(maxTicks = 100)
	public void twoWiresShareOneSpace(GameTestHelper helper) {
		helper.setBlock(new BlockPos(2, 1, 2), Blocks.STONE);
		helper.setBlock(new BlockPos(1, 2, 2), Blocks.STONE);
		BlockPos space = new BlockPos(2, 2, 2);
		int wall = Direction.WEST.ordinal();
		wire(helper, space, FLOOR, RedstoneContent.RED_ALLOY_WIRE);
		wire(helper, space, wall, RedstoneContent.RED_ALLOY_WIRE);
		PartHostBlockEntity host = helper.getBlockEntity(space, PartHostBlockEntity.class);
		helper.assertTrue(host.part(FLOOR) != null && host.part(wall) != null, Component.literal("both parts present"));
		WirePart floor = (WirePart) host.part(FLOOR);
		helper.assertTrue((floor.links() & 1 << Direction.WEST.ordinal()) != 0, Component.literal("inside corner link"));
		host.removePart(wall, true);
		helper.assertBlockPresent(RedstoneContent.PART_HOST, space);
		helper.assertTrue(host.part(FLOOR) != null && host.part(wall) == null, Component.literal("only the wall part removed"));
		host.removePart(FLOOR, true);
		helper.assertBlockNotPresent(RedstoneContent.PART_HOST, space);
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void wireDropsWhenSupportIsRemoved(GameTestHelper helper) {
		helper.setBlock(new BlockPos(2, 1, 2), Blocks.STONE);
		wire(helper, new BlockPos(2, 2, 2), FLOOR, RedstoneContent.RED_ALLOY_WIRE);
		helper.setBlock(new BlockPos(2, 1, 2), Blocks.AIR);
		helper.assertBlockNotPresent(RedstoneContent.PART_HOST, new BlockPos(2, 2, 2));
		helper.assertItemEntityPresent(RedstoneContent.RED_ALLOY_WIRE.item(), new BlockPos(2, 2, 2), 2.0);
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void insulatedColoursDoNotMix(GameTestHelper helper) {
		floor(helper, 5);
		wire(helper, new BlockPos(1, 2, 1), FLOOR, RedstoneContent.INSULATED_WIRES.get(DyeColor.RED));
		wire(helper, new BlockPos(2, 2, 1), FLOOR, RedstoneContent.INSULATED_WIRES.get(DyeColor.BLUE));
		wire(helper, new BlockPos(3, 2, 1), FLOOR, RedstoneContent.RED_ALLOY_WIRE);
		helper.setBlock(new BlockPos(0, 2, 1), Blocks.REDSTONE_BLOCK);
		helper.runAfterDelay(4, () -> {
			helper.assertTrue(wireAt(helper, new BlockPos(1, 2, 1), FLOOR).strength() > 0, Component.literal("red wire powered"));
			helper.assertValueEqual(wireAt(helper, new BlockPos(2, 2, 1), FLOOR).strength(), 0, "blue wire stays off");
			helper.assertValueEqual(wireAt(helper, new BlockPos(1, 2, 1), FLOOR).links(), 0, "red and blue are not linked");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void bundledCableCarriesOneChannelPerColour(GameTestHelper helper) {
		floor(helper, 7);
		for (int x = 0; x < 7; x++) {
			helper.setBlock(new BlockPos(x, 1, 2), Blocks.STONE);
		}
		// white in → bundled → bundled → white out → lamp; orange out stays dark
		wire(helper, new BlockPos(1, 2, 1), FLOOR, RedstoneContent.INSULATED_WIRES.get(DyeColor.WHITE));
		wire(helper, new BlockPos(2, 2, 1), FLOOR, RedstoneContent.BUNDLED_CABLE);
		wire(helper, new BlockPos(3, 2, 1), FLOOR, RedstoneContent.BUNDLED_CABLES.get(DyeColor.BLUE));
		wire(helper, new BlockPos(4, 2, 1), FLOOR, RedstoneContent.INSULATED_WIRES.get(DyeColor.WHITE));
		wire(helper, new BlockPos(3, 2, 2), FLOOR, RedstoneContent.INSULATED_WIRES.get(DyeColor.ORANGE));
		helper.setBlock(new BlockPos(5, 2, 1), Blocks.REDSTONE_LAMP);
		helper.setBlock(new BlockPos(0, 2, 1), Blocks.REDSTONE_BLOCK);
		helper.succeedWhen(() -> {
			helper.assertBlockProperty(new BlockPos(5, 2, 1), RedstoneLampBlock.LIT, true);
			helper.assertTrue(wireAt(helper, new BlockPos(3, 2, 1), FLOOR).channel(DyeColor.WHITE.getId()) > 0,
				Component.literal("white channel on"));
			helper.assertValueEqual(wireAt(helper, new BlockPos(3, 2, 1), FLOOR).channel(DyeColor.ORANGE.getId()), 0, "orange channel");
			helper.assertValueEqual(wireAt(helper, new BlockPos(3, 2, 2), FLOOR).strength(), 0, "orange wire stays off");
		});
	}

	@GameTest(maxTicks = 100)
	public void wireLinksAroundOutsideCorner(GameTestHelper helper) {
		BlockPos block = new BlockPos(2, 2, 2);
		helper.setBlock(block, Blocks.STONE);
		BlockPos top = block.above();
		BlockPos side = block.east();
		wire(helper, top, FLOOR, RedstoneContent.RED_ALLOY_WIRE);
		wire(helper, side, Direction.WEST.ordinal(), RedstoneContent.RED_ALLOY_WIRE);
		helper.setBlock(top.west(), Blocks.STONE);
		helper.setBlock(top.north(), Blocks.REDSTONE_BLOCK);
		helper.succeedWhen(() -> {
			helper.assertTrue((wireAt(helper, top, FLOOR).links() & 1 << Direction.EAST.ordinal()) != 0, Component.literal("corner link"));
			helper.assertTrue(wireAt(helper, side, Direction.WEST.ordinal()).strength() > 0, Component.literal("signal around the corner"));
		});
	}

	// --- Gates and lamps (ADR-0015). A floor gate at rotation 0 faces north: right east, back south, left west. ----------

	private static final BlockPos GATE = new BlockPos(2, 2, 2);
	private static final BlockPos FRONT = GATE.north();

	private static void gate(GameTestHelper helper, GateKind kind) {
		helper.setBlock(GATE.below(), Blocks.STONE);
		wire(helper, GATE, FLOOR, RedstoneContent.GATES.get(kind));
	}

	private static void lamp(GameTestHelper helper, BlockPos pos) {
		helper.setBlock(pos, RedstoneContent.LAMPS.get(DyeColor.LIME));
	}

	@GameTest(maxTicks = 100)
	public void notGateInvertsItsBackInput(GameTestHelper helper) {
		lamp(helper, FRONT);
		gate(helper, GateKind.NOT);
		helper.runAfterDelay(5, () -> {
			helper.assertBlockProperty(FRONT, LampBlock.LIT, true);
			helper.setBlock(GATE.south(), Blocks.REDSTONE_BLOCK);
			helper.runAfterDelay(5, () -> {
				helper.assertBlockProperty(FRONT, LampBlock.LIT, false);
				helper.succeed();
			});
		});
	}

	@GameTest(maxTicks = 100)
	public void wrenchTurnsAGate(GameTestHelper helper) {
		lamp(helper, GATE.south());
		gate(helper, GateKind.NOT);
		helper.runAfterDelay(5, () -> {
			helper.assertBlockProperty(GATE.south(), LampBlock.LIT, false); // behind the gate: its input
			PartHostBlockEntity host = (PartHostBlockEntity) helper.getBlockEntity(GATE, PartHostBlockEntity.class);
			net.minecraft.world.entity.player.Player player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
			helper.assertTrue(host.part(FLOOR).onUse(host, FLOOR, player, new net.minecraft.world.item.ItemStack(dev.hemicraft.core.item.CoreItems.WRENCH)),
				Component.literal("the wrench turns the gate"));
			helper.runAfterDelay(5, () -> {
				helper.assertValueEqual(((dev.hemicraft.redstone.gate.GatePart) host.part(FLOOR)).rotation(), 1, Component.literal("rotation"));
				helper.assertBlockProperty(GATE.south(), LampBlock.LIT, true); // now at its side, an output
				helper.succeed();
			});
		});
	}

	@GameTest(maxTicks = 100)
	public void andGateNeedsAllInputs(GameTestHelper helper) {
		lamp(helper, FRONT);
		gate(helper, GateKind.AND);
		helper.setBlock(GATE.east(), Blocks.REDSTONE_BLOCK);
		helper.setBlock(GATE.south(), Blocks.REDSTONE_BLOCK);
		helper.runAfterDelay(5, () -> {
			helper.assertBlockProperty(FRONT, LampBlock.LIT, false);
			helper.setBlock(GATE.west(), Blocks.REDSTONE_BLOCK);
			helper.runAfterDelay(5, () -> {
				helper.assertBlockProperty(FRONT, LampBlock.LIT, true);
				helper.succeed();
			});
		});
	}

	@GameTest(maxTicks = 100)
	public void repeaterGateDelaysTheSignal(GameTestHelper helper) {
		lamp(helper, FRONT);
		gate(helper, GateKind.REPEATER);
		helper.runAfterDelay(3, () -> {
			helper.setBlock(GATE.south(), Blocks.REDSTONE_BLOCK);
			helper.runAfterDelay(1, () -> helper.assertBlockProperty(FRONT, LampBlock.LIT, false));
			helper.runAfterDelay(4, () -> {
				helper.assertBlockProperty(FRONT, LampBlock.LIT, true);
				helper.succeed();
			});
		});
	}

	@GameTest(maxTicks = 120)
	public void timerGatePulses(GameTestHelper helper) {
		BlockPos lamp = GATE.east();
		lamp(helper, lamp);
		gate(helper, GateKind.TIMER);
		helper.succeedWhen(() -> helper.assertBlockProperty(lamp, LampBlock.LIT, true));
	}

	@GameTest(maxTicks = 100)
	public void gateOutputDrivesRedAlloyWire(GameTestHelper helper) {
		gate(helper, GateKind.NOT);
		helper.setBlock(FRONT.below(), Blocks.STONE);
		wire(helper, FRONT, FLOOR, RedstoneContent.RED_ALLOY_WIRE);
		helper.succeedWhen(() -> {
			WirePart wire = wireAt(helper, FRONT, FLOOR);
			helper.assertTrue(wire.strength() > 0, Component.literal("wire powered by the gate"));
			helper.assertTrue((wire.attached() & 1 << Direction.SOUTH.ordinal()) != 0, Component.literal("wire drawn into the gate"));
		});
	}

	@GameTest(maxTicks = 100)
	public void lampsFollowRedstone(GameTestHelper helper) {
		BlockPos normal = new BlockPos(1, 2, 1);
		BlockPos inverted = new BlockPos(3, 2, 1);
		lamp(helper, normal);
		helper.setBlock(inverted, RedstoneContent.INVERTED_LAMPS.get(DyeColor.RED));
		helper.assertBlockProperty(normal, LampBlock.LIT, false);
		helper.assertBlockProperty(inverted, LampBlock.LIT, false); // an old inverted lamp is dark without power (ADR-0067)
		helper.setBlock(new BlockPos(2, 2, 1), Blocks.REDSTONE_BLOCK);
		helper.assertBlockProperty(normal, LampBlock.LIT, true);
		helper.assertBlockProperty(inverted, LampBlock.LIT, true);
		helper.succeed();
	}

	// --- Bundled cables and machines (ADR-0016) -------------------------------------------------------------------------

	@GameTest(maxTicks = 200)
	public void bundledCablePowersMachine(GameTestHelper helper) {
		floor(helper, 4);
		BlockPos engine = new BlockPos(3, 2, 1);
		helper.setBlock(engine, LogisticsContent.REDSTONE_ENGINE.block());
		wire(helper, new BlockPos(1, 2, 1), FLOOR, RedstoneContent.INSULATED_WIRES.get(DyeColor.WHITE));
		wire(helper, new BlockPos(2, 2, 1), FLOOR, RedstoneContent.BUNDLED_CABLE);
		RedstoneEngineBlockEntity be = helper.getBlockEntity(engine, RedstoneEngineBlockEntity.class);
		helper.runAfterDelay(30, () -> {
			helper.assertValueEqual(be.energy().stored(), 0L, "EU without a signal");
			helper.setBlock(new BlockPos(0, 2, 1), Blocks.REDSTONE_BLOCK);
			helper.succeedWhen(() -> helper.assertTrue(be.energy().stored() > 0, Component.literal("engine runs on a bundled signal")));
		});
	}

	@GameTest(maxTicks = 100)
	public void energyStorageSendsFillGauge(GameTestHelper helper) {
		floor(helper, 4);
		BlockPos storage = new BlockPos(0, 2, 1);
		helper.setBlock(storage, EnergyContent.STORAGE.get(StorageTier.BATBOX).block());
		StorageBlockEntity be = helper.getBlockEntity(storage, StorageBlockEntity.class);
		be.energy().setStored(be.energy().capacity() / 2);
		BlockPos cable = new BlockPos(1, 2, 1);
		wire(helper, cable, FLOOR, RedstoneContent.BUNDLED_CABLE);
		wire(helper, new BlockPos(2, 2, 1), FLOOR, RedstoneContent.INSULATED_WIRES.get(DyeColor.WHITE));
		helper.setBlock(new BlockPos(3, 2, 1), RedstoneContent.LAMPS.get(DyeColor.WHITE));
		helper.succeedWhen(() -> {
			WirePart wire = wireAt(helper, cable, FLOOR);
			helper.assertTrue(wire.channel(0) > 0 && wire.channel(7) > 0, Component.literal("lower half of the gauge on"));
			helper.assertValueEqual(wire.channel(8), 0, "upper half of the gauge");
			helper.assertBlockProperty(new BlockPos(3, 2, 1), LampBlock.LIT, true);
		});
	}
	/** With two parts in one block the outline (and pick) is the part the player looks at, not the whole block. */
	@GameTest
	public void outlineFollowsLookedAtPart(GameTestHelper helper) {
		BlockPos pos = new BlockPos(2, 2, 2);
		int wall = Direction.NORTH.ordinal();
		helper.setBlock(pos.below(), Blocks.STONE);
		helper.setBlock(pos.north(), Blocks.STONE);
		wire(helper, pos, FLOOR, RedstoneContent.RED_ALLOY_WIRE);
		wire(helper, pos, wall, RedstoneContent.RED_ALLOY_WIRE);
		PartHostBlockEntity host = helper.getBlockEntity(pos, PartHostBlockEntity.class);
		net.minecraft.world.entity.player.Player player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
		net.minecraft.world.phys.Vec3 centre = net.minecraft.world.phys.Vec3.atCenterOf(helper.absolutePos(pos));
		// from above, looking straight down: the floor wire
		player.snapTo(centre.x, centre.y + 1.0 - player.getEyeHeight(), centre.z, 0.0F, 90.0F);
		helper.assertValueEqual(host.pick(player), FLOOR, "part picked from above");
		helper.assertTrue(host.shapeFor(player).max(Direction.Axis.Y) < 0.5, Component.literal("outline from above is the floor wire"));
		// from the south at mid height, looking north: the wall wire
		player.snapTo(centre.x, centre.y - player.getEyeHeight(), centre.z + 1.5, 180.0F, 0.0F);
		player.setYHeadRot(180.0F); // living entities look along their head rotation
		player.yHeadRotO = 180.0F;
		helper.assertValueEqual(host.pick(player), wall, "part picked from the south");
		helper.assertTrue(host.shapeFor(player).max(Direction.Axis.Z) < 0.5, Component.literal("outline from the south is the wall wire"));
		helper.succeed();
	}

	@GameTest
	public void lightFixturesHangOnFacesAndLight(GameTestHelper helper) {
		BlockPos fixture = new BlockPos(1, 2, 1);
		helper.setBlock(fixture.south(), Blocks.STONE);
		helper.setBlock(fixture, RedstoneContent.FIXTURES.get(LightFixtureBlock.Kind.FIXTURE).get(DyeColor.RED).defaultBlockState()
			.setValue(LightFixtureBlock.FACING, Direction.NORTH));
		helper.assertBlockProperty(fixture, LampBlock.LIT, false);
		net.minecraft.world.phys.shapes.VoxelShape shape = helper.getBlockState(fixture).getShape(helper.getLevel(), helper.absolutePos(fixture));
		helper.assertValueEqual(shape.min(Direction.Axis.Z), 9 / 16.0, "fixture on a south wall reaches 7 pixels north");
		helper.assertValueEqual(shape.max(Direction.Axis.Z), 1.0, "fixture touches its wall");
		BlockPos cage = new BlockPos(3, 2, 1);
		helper.setBlock(cage.below(), Blocks.STONE);
		helper.setBlock(cage, RedstoneContent.FIXTURES.get(LightFixtureBlock.Kind.CAGE).get(DyeColor.LIME).defaultBlockState());
		helper.assertBlockProperty(cage, LampBlock.LIT, false);
		helper.setBlock(fixture.above(), Blocks.REDSTONE_BLOCK);
		helper.setBlock(cage.south(), Blocks.REDSTONE_BLOCK);
		helper.runAfterDelay(2, () -> {
			helper.assertBlockProperty(fixture, LampBlock.LIT, true);
			helper.assertBlockProperty(cage, LampBlock.LIT, true);
			helper.setBlock(fixture.south(), Blocks.AIR);
			helper.runAfterDelay(2, () -> {
				helper.assertBlockNotPresent(RedstoneContent.FIXTURES.get(LightFixtureBlock.Kind.FIXTURE).get(DyeColor.RED), fixture);
				helper.succeed();
			});
		});
	}

	/** Project bench (ADR-0034): crafting takes from the store first, so the grid pattern stays. */
	@GameTest(maxTicks = 20)
	public void projectBenchCraftsFromStore(GameTestHelper helper) {
		BlockPos pos = new BlockPos(1, 2, 1);
		helper.setBlock(pos, RedstoneContent.PROJECT_BENCH);
		dev.hemicraft.redstone.bench.ProjectBenchBlockEntity bench = helper.getBlockEntity(pos,
			dev.hemicraft.redstone.bench.ProjectBenchBlockEntity.class);
		bench.setItem(1, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_PLANKS));
		bench.setItem(4, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_PLANKS));
		bench.setItem(12, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_PLANKS, 3));
		net.minecraft.world.entity.player.Player player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
		dev.hemicraft.redstone.bench.ProjectBenchMenu menu = new dev.hemicraft.redstone.bench.ProjectBenchMenu(1,
			player.getInventory(), bench);
		menu.broadcastChanges();
		net.minecraft.world.item.ItemStack result = menu.getSlot(dev.hemicraft.redstone.bench.ProjectBenchMenu.RESULT).getItem();
		helper.assertTrue(result.is(net.minecraft.world.item.Items.STICK) && result.getCount() == 4, "sticks shown, got " + result);
		// shift-click crafts until the store runs dry: 3 store planks feed one craft, then the grid itself is used
		menu.quickMoveStack(player, dev.hemicraft.redstone.bench.ProjectBenchMenu.RESULT);
		helper.assertValueEqual(bench.getItem(12).getCount(), 1, "store planks after one craft");
		helper.assertValueEqual(bench.getItem(1).getCount(), 1, "grid pattern kept");
		menu.quickMoveStack(player, dev.hemicraft.redstone.bench.ProjectBenchMenu.RESULT);
		helper.assertTrue(bench.getItem(12).isEmpty() && bench.getItem(1).getCount() == 1, "second craft: one from the store, one from the grid");
		helper.assertValueEqual(player.getInventory().countItem(net.minecraft.world.item.Items.STICK), 8, "sticks in the inventory");
		helper.succeed();
	}

	/** Segment display (ADR-0034): shows the signal strength as a digit and follows it. */
	@GameTest(maxTicks = 40)
	public void segmentDisplayShowsSignalStrength(GameTestHelper helper) {
		BlockPos display = new BlockPos(2, 2, 2);
		helper.setBlock(display, RedstoneContent.SEGMENT_DISPLAY);
		helper.assertBlockProperty(display, dev.hemicraft.redstone.lamp.SegmentDisplayBlock.VALUE, 0);
		helper.setBlock(display.west(), Blocks.REDSTONE_BLOCK);
		helper.assertBlockProperty(display, dev.hemicraft.redstone.lamp.SegmentDisplayBlock.VALUE, 15);
		helper.setBlock(display.west(), Blocks.AIR);
		helper.setBlock(display.east().below(), Blocks.STONE);
		helper.setBlock(display.east(), Blocks.LEVER.defaultBlockState()
			.setValue(net.minecraft.world.level.block.LeverBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR));
		helper.assertBlockProperty(display, dev.hemicraft.redstone.lamp.SegmentDisplayBlock.VALUE, 0);
		helper.pullLever(display.east());
		helper.assertBlockProperty(display, dev.hemicraft.redstone.lamp.SegmentDisplayBlock.VALUE, 15);
		helper.succeed();
	}

	@GameTest(maxTicks = 200)
	public void timerKeepsRunningAfterFrameMove(GameTestHelper helper) {
		BlockPos at = new BlockPos(2, 2, 1);
		helper.setBlock(at.below(), Blocks.STONE);
		wire(helper, at, FLOOR, RedstoneContent.GATES.get(GateKind.TIMER));
		boolean[] seen = new boolean[2];
		helper.startSequence()
			.thenExecuteAfter(5, () -> dev.hemicraft.automation.FrameMover.move(helper.getLevel(),
				java.util.List.of(helper.absolutePos(at.below()), helper.absolutePos(at)), Direction.EAST))
			.thenWaitUntil(() -> {
				PartHostBlockEntity host = helper.getBlockEntity(at.east(), PartHostBlockEntity.class);
				seen[((dev.hemicraft.redstone.gate.GatePart) host.part(FLOOR)).output(GateKind.FRONT) > 0 ? 1 : 0] = true;
				helper.assertTrue(seen[0] && seen[1], Component.literal("the moved timer should still pulse"));
			})
			.thenSucceed();
	}
}

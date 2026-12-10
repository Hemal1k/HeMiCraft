package dev.hemicraft.gametest;

import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.energy.EnergyContent;
import dev.hemicraft.energy.cable.CableType;
import dev.hemicraft.energy.generator.CreativeGeneratorBlockEntity;
import dev.hemicraft.logistics.LogisticsContent;
import dev.hemicraft.logistics.fluid.FloodGateBlockEntity;
import dev.hemicraft.logistics.fluid.PumpBlockEntity;
import dev.hemicraft.logistics.fluid.TankBlockEntity;
import dev.hemicraft.logistics.pipe.FluidPipeBlockEntity;
import dev.hemicraft.logistics.pipe.PipeType;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.base.SingleFluidStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.material.Fluids;

/** Phase 6: fluid pipes, tanks, pump and flood gate. */
public final class FluidGameTest {
	private static final long BUCKET = FluidConstants.BUCKET;

	private static TankBlockEntity tank(GameTestHelper helper, BlockPos pos) {
		helper.setBlock(pos, LogisticsContent.TANK);
		return helper.getBlockEntity(pos, TankBlockEntity.class);
	}

	private static void fill(SingleFluidStorage storage, FluidVariant variant, long amount) {
		storage.variant = variant;
		storage.amount = amount;
	}

	/** Creative LV generator feeding {@code pos} through one tin cable placed at {@code cable}. */
	private static void power(GameTestHelper helper, BlockPos generator, BlockPos cable) {
		helper.setBlock(generator, EnergyContent.CREATIVE_GENERATOR.block());
		helper.getBlockEntity(generator, CreativeGeneratorBlockEntity.class).setTier(EnergyTier.LV);
		helper.setBlock(cable, EnergyContent.CABLES.get(CableType.TIN));
	}

	@GameTest(maxTicks = 400)
	public void fluidFlowsThroughPipes(GameTestHelper helper) {
		TankBlockEntity source = tank(helper, new BlockPos(1, 1, 3));
		fill(source.tank, FluidVariant.of(Fluids.LAVA), 4 * BUCKET);
		power(helper, new BlockPos(2, 1, 1), new BlockPos(2, 1, 2));
		helper.setBlock(new BlockPos(2, 1, 3), LogisticsContent.FLUID_PIPES.get(PipeType.WOODEN));
		helper.setBlock(new BlockPos(3, 1, 3), LogisticsContent.FLUID_PIPES.get(PipeType.STONE));
		helper.setBlock(new BlockPos(4, 1, 3), LogisticsContent.FLUID_PIPES.get(PipeType.GOLD));
		TankBlockEntity target = tank(helper, new BlockPos(5, 1, 3));
		helper.assertBlockProperty(new BlockPos(2, 1, 3), PipeBlock.WEST, true);
		helper.assertBlockProperty(new BlockPos(4, 1, 3), PipeBlock.EAST, true);
		helper.succeedWhen(() -> {
			helper.assertValueEqual(source.tank.amount, 0L, "lava left in the source tank");
			helper.assertValueEqual(target.tank.amount, 4 * BUCKET, "lava in the target tank");
			helper.assertTrue(target.tank.variant.isOf(Fluids.LAVA), Component.literal("target holds lava"));
		});
	}

	@GameTest(maxTicks = 60)
	public void woodenFluidPipeNeedsEnergy(GameTestHelper helper) {
		TankBlockEntity source = tank(helper, new BlockPos(1, 1, 1));
		fill(source.tank, FluidVariant.of(Fluids.WATER), 4 * BUCKET);
		helper.setBlock(new BlockPos(2, 1, 1), LogisticsContent.FLUID_PIPES.get(PipeType.WOODEN));
		helper.setBlock(new BlockPos(3, 1, 1), LogisticsContent.FLUID_PIPES.get(PipeType.STONE));
		helper.runAfterDelay(50, () -> {
			helper.assertValueEqual(source.tank.amount, 4 * BUCKET, "nothing extracted without EU");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 60)
	public void voidFluidPipeDeletesFluid(GameTestHelper helper) {
		helper.setBlock(new BlockPos(1, 1, 1), LogisticsContent.FLUID_PIPES.get(PipeType.VOID));
		FluidPipeBlockEntity pipe = helper.getBlockEntity(new BlockPos(1, 1, 1), FluidPipeBlockEntity.class);
		fill(pipe.tank(), FluidVariant.of(Fluids.WATER), 100 * FluidPipeBlockEntity.DROPLETS_PER_MB);
		helper.succeedWhen(() -> helper.assertValueEqual(pipe.tank().amount, 0L, "fluid in the void pipe"));
	}

	@GameTest
	public void tankColumnActsAsOne(GameTestHelper helper) {
		TankBlockEntity bottom = tank(helper, new BlockPos(1, 1, 1));
		TankBlockEntity top = tank(helper, new BlockPos(1, 2, 1));
		try (Transaction transaction = Transaction.openOuter()) {
			helper.assertValueEqual(bottom.storage(null).insert(FluidVariant.of(Fluids.WATER), 20 * BUCKET, transaction), 20 * BUCKET, "filled from below");
			helper.assertValueEqual(top.tank.amount, 4 * BUCKET, "the rest is in the tank above");
			helper.assertValueEqual(top.storage(null).extract(FluidVariant.of(Fluids.WATER), 20 * BUCKET, transaction), 20 * BUCKET, "emptied from above");
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void stackedTanksSettle(GameTestHelper helper) {
		TankBlockEntity bottom = tank(helper, new BlockPos(1, 1, 1));
		TankBlockEntity top = tank(helper, new BlockPos(1, 2, 1));
		fill(top.tank, FluidVariant.of(Fluids.WATER), 8 * BUCKET);
		helper.succeedWhen(() -> {
			helper.assertValueEqual(bottom.tank.amount, 8 * BUCKET, "water in the bottom tank");
			helper.assertValueEqual(top.tank.amount, 0L, "water in the top tank");
		});
	}

	/** A walled 3x3 lava pool at y 1, the pump two blocks above its middle. */
	@GameTest(maxTicks = 400)
	public void pumpDrainsLava(GameTestHelper helper) {
		floor(helper, 4);
		for (int x = 0; x <= 4; x++) {
			for (int z = 0; z <= 4; z++) {
				boolean inside = x >= 1 && x <= 3 && z >= 1 && z <= 3;
				helper.setBlock(new BlockPos(x, 1, z), inside ? Blocks.LAVA : Blocks.STONE);
			}
		}
		helper.setBlock(new BlockPos(2, 3, 2), LogisticsContent.PUMP);
		PumpBlockEntity pump = helper.getBlockEntity(new BlockPos(2, 3, 2), PumpBlockEntity.class);
		power(helper, new BlockPos(2, 5, 2), new BlockPos(2, 4, 2));
		helper.succeedWhen(() -> {
			helper.assertValueEqual(pump.tank.amount, 9 * BUCKET, "lava pumped");
			for (int x = 1; x <= 3; x++) {
				for (int z = 1; z <= 3; z++) {
					helper.assertBlockNotPresent(Blocks.LAVA, new BlockPos(x, 1, z));
				}
			}
		});
	}

	@GameTest(maxTicks = 200)
	public void pumpRemovesWater(GameTestHelper helper) {
		floor(helper, 4);
		for (int x = 1; x <= 3; x++) {
			for (int z = 1; z <= 3; z++) {
				helper.setBlock(new BlockPos(x, 1, z), x == 2 && z == 2 ? Blocks.WATER : Blocks.STONE);
			}
		}
		helper.setBlock(new BlockPos(2, 2, 2), LogisticsContent.PUMP);
		PumpBlockEntity pump = helper.getBlockEntity(new BlockPos(2, 2, 2), PumpBlockEntity.class);
		power(helper, new BlockPos(2, 4, 2), new BlockPos(2, 3, 2));
		helper.succeedWhen(() -> {
			helper.assertValueEqual(pump.tank.amount, BUCKET, "water pumped");
			helper.assertBlockNotPresent(Blocks.WATER, new BlockPos(2, 1, 2));
		});
	}

	/** Solid ground under the test area, so fluids cannot leak downwards. */
	private static void floor(GameTestHelper helper, int size) {
		for (int x = 0; x <= size; x++) {
			for (int z = 0; z <= size; z++) {
				helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
			}
		}
	}

	/** A closed 3x3 basin two blocks deep; the flood gate sits in the middle of the upper layer. */
	@GameTest(maxTicks = 100)
	public void floodGateFillsFromTheBottom(GameTestHelper helper) {
		floor(helper, 4);
		for (int y = 1; y <= 2; y++) {
			for (int x = 0; x <= 4; x++) {
				for (int z = 0; z <= 4; z++) {
					boolean inside = x >= 1 && x <= 3 && z >= 1 && z <= 3;
					helper.setBlock(new BlockPos(x, y, z), inside ? Blocks.AIR : Blocks.STONE);
				}
			}
		}
		helper.setBlock(new BlockPos(2, 2, 2), LogisticsContent.FLOOD_GATE);
		FloodGateBlockEntity gate = helper.getBlockEntity(new BlockPos(2, 2, 2), FloodGateBlockEntity.class);
		fill(gate.tank, FluidVariant.of(Fluids.WATER), 2 * BUCKET);
		helper.succeedWhen(() -> {
			helper.assertValueEqual(gate.tank.amount, 0L, "water left in the flood gate");
			int lower = 0;
			for (int x = 1; x <= 3; x++) {
				for (int z = 1; z <= 3; z++) {
					lower += helper.getLevel().getFluidState(helper.absolutePos(new BlockPos(x, 1, z))).isSource() ? 1 : 0;
					if (!(x == 2 && z == 2)) {
						helper.assertFalse(helper.getLevel().getFluidState(helper.absolutePos(new BlockPos(x, 2, z))).isSource(),
							Component.literal("source on the upper layer before the lower one is full"));
					}
				}
			}
			helper.assertTrue(lower >= 2, Component.literal("sources on the bottom layer: " + lower));
		});
	}
}

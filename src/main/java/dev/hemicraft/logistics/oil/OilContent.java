package dev.hemicraft.logistics.oil;

import dev.hemicraft.HeMiCraft;
import dev.hemicraft.core.registry.Reg;
import dev.hemicraft.core.registry.Tab;
import dev.hemicraft.logistics.engine.CombustionFuels;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** Oil and fuel (BuildCraft's classic two fluids), their blocks, buckets and combustion values. */
public final class OilContent {
	/** Oil is thick: slow, short spread. */
	public static final HCFluid.Kind OIL = register("oil", new HCFluid.Kind(20, 2, 2), MapColor.COLOR_BLACK,
		"Oil", "Oil Bucket");
	public static final HCFluid.Kind FUEL = register("fuel", new HCFluid.Kind(5, 4, 1), MapColor.COLOR_YELLOW,
		"Fuel", "Fuel Bucket");

	/** Combustion engine values: EU/t (in milli-EU) when warm and burn ticks per bucket. */
	public static final long OIL_MILLI_EU = 10_000;
	public static final int OIL_TICKS = 2_000;
	public static final long FUEL_MILLI_EU = 24_000;
	public static final int FUEL_TICKS = 5_000;

	private OilContent() {
	}

	private static HCFluid.Kind register(String name, HCFluid.Kind kind, MapColor color, String fluidNames, String bucketNames) {
		ResourceKey<Item> bucket = ResourceKey.create(Registries.ITEM, HeMiCraft.id(name + "_bucket"));
		kind.fluid = Registry.register(BuiltInRegistries.FLUID, HeMiCraft.id(name), new HCFluid(kind, Fluid.Properties.of()
			.bucketItem(bucket).soundEvent(SoundEvents.BUCKET_FILL).explosionResistance(100.0F)));
		kind.block = Reg.block(name, p -> new LiquidBlock(kind.fluid, p), BlockBehaviour.Properties.of()
			.mapColor(color).replaceable().noCollision().strength(100.0F).pushReaction(PushReaction.POPPED).noLootTable().liquid()
			.noSound(), fluidNames, Reg.BlockModel.CUSTOM, null, null);
		kind.bucket = Reg.item(name + "_bucket", p -> new BucketItem(kind.fluid, p),
			new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1), bucketNames, Reg.ItemModel.FLAT, Tab.LOGISTICS);
		return kind;
	}

	public static void init() {
		CombustionFuels.register(OIL.source(), OIL_MILLI_EU, OIL_TICKS);
		CombustionFuels.register(FUEL.source(), FUEL_MILLI_EU, FUEL_TICKS);
	}
}

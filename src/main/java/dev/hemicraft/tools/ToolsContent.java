package dev.hemicraft.tools;

import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.core.registry.Reg;
import dev.hemicraft.core.registry.Tab;
import dev.hemicraft.energy.item.ElectricItem;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import team.reborn.energy.api.EnergyStorage;
import team.reborn.energy.api.base.SimpleEnergyItem;

/**
 * Phase 9 electric tools (ADR-0020), armour and packs (ADR-0021). Numbers follow IC2: capacity, EU per use, mining
 * speed and level.
 */
public final class ToolsContent {
	private static final List<ElectricItem> ELECTRIC = new ArrayList<>();

	public static final ElectricToolItem MINING_DRILL = tool("mining_drill", "Mining Drill",
		p -> new ElectricToolItem(EnergyTier.LV, 30_000, 50, p),
		drill(BlockTags.INCORRECT_FOR_IRON_TOOL, 8.0F).attributes(attack(3.0F, -2.8F)));
	public static final ElectricToolItem DIAMOND_DRILL = tool("diamond_drill", "Diamond Drill",
		p -> new ElectricToolItem(EnergyTier.LV, 30_000, 80, p),
		drill(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 16.0F).attributes(attack(4.0F, -2.8F)));
	public static final ChainsawItem CHAINSAW = tool("chainsaw", "Chainsaw",
		p -> new ChainsawItem(EnergyTier.LV, 30_000, 50, p), chainsaw().attributes(attack(6.0F, -2.6F)));
	public static final ElectricWrenchItem ELECTRIC_WRENCH = tool("electric_wrench", "Electric Wrench",
		p -> new ElectricWrenchItem(12_000, p), new Item.Properties());
	public static final ElectricTreetapItem ELECTRIC_TREETAP = tool("electric_treetap",
		"Electric Treetap", p -> new ElectricTreetapItem(10_000, p), new Item.Properties());
	public static final ScannerItem OD_SCANNER = tool("od_scanner", "OD Scanner",
		p -> new ScannerItem(EnergyTier.LV, 10_000, 50, 2, p), new Item.Properties());
	public static final NanoSaberItem NANO_SABER = tool("nano_saber", "Nano Saber",
		p -> new NanoSaberItem(EnergyTier.MV, 160_000, 100, p), new Item.Properties());
	public static final ScannerItem OV_SCANNER = tool("ov_scanner", "OV Scanner",
		p -> new ScannerItem(EnergyTier.MV, 100_000, 250, 4, p), new Item.Properties());

	public static final MiningLaserItem MINING_LASER = tool("mining_laser", "Mining Laser", MiningLaserItem::new, new Item.Properties());
	public static final WindMeterItem WIND_METER = tool("wind_meter", "Wind Meter", WindMeterItem::new, new Item.Properties());

	// --- Armour and packs (ADR-0021) ----------------------------------------------------------------------------
	public static final ElectricArmorItem NANO_HELMET = armor(ElectricArmorItem.Suit.NANO, ArmorType.HELMET, "nano_helmet",
		"NanoSuit Helmet");
	public static final ElectricArmorItem NANO_CHESTPLATE = armor(ElectricArmorItem.Suit.NANO, ArmorType.CHESTPLATE, "nano_chestplate",
		"NanoSuit Bodyarmor");
	public static final ElectricArmorItem NANO_LEGGINGS = armor(ElectricArmorItem.Suit.NANO, ArmorType.LEGGINGS, "nano_leggings",
		"NanoSuit Leggings");
	public static final ElectricArmorItem NANO_BOOTS = armor(ElectricArmorItem.Suit.NANO, ArmorType.BOOTS, "nano_boots",
		"NanoSuit Boots");
	public static final ElectricArmorItem QUANTUM_HELMET = armor(ElectricArmorItem.Suit.QUANTUM, ArmorType.HELMET, "quantum_helmet",
		"QuantumSuit Helmet");
	public static final ElectricArmorItem QUANTUM_CHESTPLATE = armor(ElectricArmorItem.Suit.QUANTUM, ArmorType.CHESTPLATE,
		"quantum_chestplate", "QuantumSuit Bodyarmor");
	public static final ElectricArmorItem QUANTUM_LEGGINGS = armor(ElectricArmorItem.Suit.QUANTUM, ArmorType.LEGGINGS,
		"quantum_leggings", "QuantumSuit Leggings");
	public static final ElectricArmorItem QUANTUM_BOOTS = armor(ElectricArmorItem.Suit.QUANTUM, ArmorType.BOOTS, "quantum_boots",
		"QuantumSuit Boots");
	public static final EnergyPackItem BATPACK = wearable("batpack", "BatPack",
		p -> new EnergyPackItem(EnergyTier.LV, 60_000, "batpack", p));
	public static final EnergyPackItem ADVANCED_BATPACK = wearable("advanced_batpack", "Advanced BatPack",
		p -> new EnergyPackItem(EnergyTier.MV, 600_000, "advanced_batpack", p));
	public static final EnergyPackItem LAPPACK = wearable("lappack", "LapPack",
		p -> new EnergyPackItem(EnergyTier.EV, 10_000_000, "lappack", p));
	public static final JetpackItem JETPACK = wearable("electric_jetpack", "Electric Jetpack",
		p -> new JetpackItem(30_000, p));

	private ToolsContent() {
	}

	private static <I extends Item & ElectricItem> I tool(String name, String names, Function<Item.Properties, I> factory,
			Item.Properties properties) {
		I item = Reg.item(name, factory, properties, names, Reg.ItemModel.HANDHELD, Tab.TOOLS);
		ELECTRIC.add(item);
		return item;
	}

	private static <I extends Item & ElectricItem> I wearable(String name, String names, Function<Item.Properties, I> factory) {
		I item = Reg.item(name, factory, new Item.Properties(), names, Reg.ItemModel.FLAT, Tab.TOOLS);
		ELECTRIC.add(item);
		return item;
	}

	private static ElectricArmorItem armor(ElectricArmorItem.Suit suit, ArmorType type, String name, String names) {
		return wearable(name, names, p -> new ElectricArmorItem(suit, type, p));
	}

	private static HolderGetter<Block> blocks() {
		return BuiltInRegistries.acquireBootstrapRegistrationLookup(BuiltInRegistries.BLOCK);
	}

	/** Pickaxe and shovel in one, harvesting what {@code incorrect} does not exclude. */
	private static Item.Properties drill(TagKey<Block> incorrect, float speed) {
		HolderGetter<Block> blocks = blocks();
		return new Item.Properties().component(DataComponents.TOOL, new Tool(List.of(
			Tool.Rule.deniesDrops(blocks.getOrThrow(incorrect)),
			Tool.Rule.minesAndDrops(blocks.getOrThrow(BlockTags.MINEABLE_WITH_PICKAXE), speed),
			Tool.Rule.minesAndDrops(blocks.getOrThrow(BlockTags.MINEABLE_WITH_SHOVEL), speed)), 1.0F, 0, true));
	}

	/** Axe at speed 12 that also cuts cobwebs, leaves and wool like shears. */
	private static Item.Properties chainsaw() {
		HolderGetter<Block> blocks = blocks();
		return new Item.Properties().component(DataComponents.TOOL, new Tool(List.of(
			Tool.Rule.deniesDrops(blocks.getOrThrow(BlockTags.INCORRECT_FOR_IRON_TOOL)),
			Tool.Rule.minesAndDrops(blocks.getOrThrow(BlockTags.MINEABLE_WITH_AXE), 12.0F),
			Tool.Rule.minesAndDrops(HolderSet.direct(BuiltInRegistries.BLOCK.wrapAsHolder(Blocks.COBWEB)), 15.0F),
			Tool.Rule.overrideSpeed(blocks.getOrThrow(BlockTags.LEAVES), 15.0F),
			Tool.Rule.overrideSpeed(blocks.getOrThrow(BlockTags.WOOL), 5.0F)), 1.0F, 0, true));
	}

	private static ItemAttributeModifiers attack(float damage, float speed) {
		return ItemAttributeModifiers.builder()
			.add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, damage, AttributeModifier.Operation.ADD_VALUE),
				EquipmentSlotGroup.MAINHAND)
			.add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, speed, AttributeModifier.Operation.ADD_VALUE),
				EquipmentSlotGroup.MAINHAND)
			.build();
	}

	public static void init() {
		for (ElectricItem item : ELECTRIC) {
			long capacity = item.capacity();
			long input = item.tier().packet();
			long output = item.getEnergyMaxOutput(ItemStack.EMPTY);
			EnergyStorage.ITEM.registerForItems((stack, context) -> SimpleEnergyItem.createStorage(context, capacity, input, output),
				(Item) item);
		}
		ElectricArmorEvents.register();
	}
}

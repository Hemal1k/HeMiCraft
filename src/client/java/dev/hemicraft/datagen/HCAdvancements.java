package dev.hemicraft.datagen;

import dev.hemicraft.HeMiCraft;
import dev.hemicraft.worldgen.RuinKind;
import dev.hemicraft.worldgen.HCFeatures;
import dev.hemicraft.worldgen.VolcanoKind;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricAdvancementProvider;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementRequirements;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.advancements.predicates.LocationPredicate;
import net.minecraft.advancements.triggers.InventoryChangeTrigger;
import net.minecraft.advancements.triggers.PlayerTrigger;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.levelgen.structure.Structure;

/** The advancement tab: a path through the mod, from the first resin to the last machine. */
final class HCAdvancements extends FabricAdvancementProvider {
	private static final AdvancementType TASK = AdvancementType.TASK;
	private static final AdvancementType GOAL = AdvancementType.GOAL;
	private static final AdvancementType CHALLENGE = AdvancementType.CHALLENGE;

	/** Done when the player holds {@code item}; places ({@link #PLACES}) are reached instead. */
	record Step(String id, String parent, String item, AdvancementType type, String title, String text) {
		String key() {
			return "advancements.hemicraft." + id;
		}
	}

	/** Parents come first. */
	static final List<Step> STEPS = List.of(
		new Step("root", "", "engineers_manual", TASK, "HeMiCraft", "Machines, pipes and redstone logic"),

		new Step("resin", "root", "sticky_resin", TASK, "Sticky Business", "Tap a rubber tree with a treetap"),
		new Step("rubber", "resin", "rubber", TASK, "Well Insulated", "Smelt resin into rubber"),
		new Step("circuit", "rubber", "electronic_circuit", TASK, "Thinking Small", "Make an electronic circuit"),
		new Step("generator", "circuit", "generator", TASK, "Let There Be Power", "Build a generator"),
		new Step("macerator", "generator", "macerator", TASK, "Twice the Ore", "Build a macerator: every ore gives two crushed ores"),
		new Step("storage", "generator", "batbox", TASK, "For a Rainy Day", "Store energy in a BatBox"),
		new Step("farm", "storage", "farming_machine", TASK, "Green Fingers Not Needed", "Build a farming machine"),
		new Step("solar", "storage", "solar_panel", TASK, "Free Lunch", "Build a solar panel"),
		new Step("advanced_casing", "macerator", "advanced_machine_casing", TASK, "Heavy Duty", "Make an advanced machine casing"),
		new Step("plant", "advanced_casing", "industrial_plant", GOAL, "Economies of Scale", "Make an industrial plant, which does the work of 16 machines"),
		new Step("reactor", "advanced_casing", "nuclear_reactor", GOAL, "Handle With Care", "Build a nuclear reactor"),
		new Step("uu_matter", "advanced_casing", "uu_matter", CHALLENGE, "Something From Nothing", "Make UU-matter in a mass fabricator"),
		new Step("teleporter", "advanced_casing", "teleporter", GOAL, "Here and There", "Build a teleporter"),

		new Step("drill", "storage", "mining_drill", TASK, "Rock and Roll", "Make a mining drill"),
		new Step("backpack", "drill", "field_backpack", TASK, "Packed", "Make a field backpack"),
		new Step("jetpack", "drill", "electric_jetpack", TASK, "Mind Your Head", "Make an electric jetpack"),
		new Step("quantum", "jetpack", "quantum_chestplate", CHALLENGE, "Nothing Can Touch Me", "Make a quantum chestplate"),

		new Step("pipe", "root", "wooden_pipe", TASK, "Going With the Flow", "Make an extraction pipe to take items out of a chest"),
		new Step("sorting", "pipe", "diamond_pipe", TASK, "All Sorted", "Make a sorting pipe to sort items"),
		new Step("terminal", "sorting", "storage_terminal", TASK, "Where Did I Put It?", "Make a storage terminal"),
		new Step("quarry", "sorting", "quarry", GOAL, "A Hole in the Ground", "Build a quarry"),
		new Step("oil", "pipe", "oil_bucket", TASK, "Black Gold", "Fill a bucket with oil"),
		new Step("fuel", "oil", "fuel_bucket", TASK, "Refined Taste", "Refine oil into fuel"),

		new Step("red_alloy", "root", "red_alloy_wire", TASK, "Rewired", "Make a red alloy wire"),
		new Step("gate", "red_alloy", "and_gate", TASK, "Perfectly Logical", "Make an AND gate"),
		new Step("frame", "gate", "frame_motor", GOAL, "Moving Day", "Build a frame motor and move whole buildings"),

		new Step("ruins", "root", "derelict_machine", TASK, "Those Before Us", "Find the ruins of an older industry"),
		new Step("lost_town", "ruins", "rusty_plating", GOAL, "Ghost Town", "Find a lost town"),
		new Step("volcano", "ruins", "volcanic_basalt", TASK, "Playing With Fire", "Climb a volcano"),
		new Step("oil_barrens", "ruins", "tank", TASK, "Oil Country", "Find the oil barrens"));
	private static final List<String> PLACES = List.of("ruins", "lost_town", "volcano", "oil_barrens");

	HCAdvancements(FabricPackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
		super(output, registries);
	}

	@Override
	public void generateAdvancement(HolderLookup.Provider registries, Consumer<AdvancementHolder> output) {
		Map<String, AdvancementHolder> done = new HashMap<>();
		for (Step step : STEPS) {
			Item item = BuiltInRegistries.ITEM.getOptional(HeMiCraft.id(step.item)).orElseThrow(() -> new IllegalStateException(step.item));
			Component title = Component.translatable(step.key() + ".title");
			Component text = Component.translatable(step.key() + ".description");
			Advancement.Builder builder = Advancement.Builder.advancement().requirements(AdvancementRequirements.Strategy.OR);
			if (step.parent.isEmpty()) {
				// the manual may be turned off in the config; then the tab opens with the first resin
				builder.rootDisplay(item, title, text, HeMiCraft.id("block/machine_casing"), step.type, false, false, false)
					.addCriterion("resin", InventoryChangeTrigger.TriggerInstance.hasItems(
						BuiltInRegistries.ITEM.getValue(HeMiCraft.id("sticky_resin"))));
			} else {
				builder.parent(done.get(step.parent)).display(item, title, text, step.type, true, true, false);
			}
			if (PLACES.contains(step.id)) {
				places(step.id, registries, builder);
			} else {
				builder.addCriterion("item", InventoryChangeTrigger.TriggerInstance.hasItems(item));
			}
			AdvancementHolder holder = builder.build(HeMiCraft.id("main/" + step.id));
			done.put(step.id, holder);
			output.accept(holder);
		}
	}

	private static void places(String id, HolderLookup.Provider registries, Advancement.Builder builder) {
		switch (id) {
			case "ruins" -> {
				for (RuinKind kind : RuinKind.values()) {
					structure(registries, builder, kind.id, kind.structure());
				}
			}
			case "lost_town" -> structure(registries, builder, "town", RuinKind.LOST_TOWN.structure());
			case "volcano" -> {
				for (VolcanoKind kind : VolcanoKind.values()) {
					structure(registries, builder, kind.getSerializedName(), HCFeatures.volcano(kind));
				}
			}
			default -> builder.addCriterion("biome", PlayerTrigger.TriggerInstance.located(
				LocationPredicate.Builder.inBiome(registries.lookupOrThrow(Registries.BIOME).getOrThrow(HCFeatures.OIL_BARRENS))));
		}
	}

	private static void structure(HolderLookup.Provider registries, Advancement.Builder builder, String name, ResourceKey<Structure> key) {
		builder.addCriterion(name, PlayerTrigger.TriggerInstance.located(
			LocationPredicate.Builder.inStructure(registries.lookupOrThrow(Registries.STRUCTURE).getOrThrow(key))));
	}

	@Override
	public String getName() {
		return "HeMiCraft advancements";
	}
}

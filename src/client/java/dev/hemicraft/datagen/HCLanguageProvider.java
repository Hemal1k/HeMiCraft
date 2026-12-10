package dev.hemicraft.datagen;

import dev.hemicraft.tools.WindMeterItem;
import dev.hemicraft.tools.MiningLaserItem;
import dev.hemicraft.logistics.terminal.WirelessTerminalItem;
import dev.hemicraft.client.compat.TerminalRecipes;
import dev.hemicraft.client.screen.TerminalScreen;
import dev.hemicraft.processing.plant.PlantBlock;
import dev.hemicraft.client.screen.EnergyMonitorScreen;
import dev.hemicraft.client.sound.MachineSounds;
import dev.hemicraft.client.compat.ExtraRecipeViews;
import dev.hemicraft.client.guide.GuideScreen;
import dev.hemicraft.client.map.MapText;
import dev.hemicraft.client.settings.ModSettings;
import dev.hemicraft.core.registry.CreativeTabs;
import dev.hemicraft.core.registry.Reg;
import dev.hemicraft.core.registry.Tab;
import dev.hemicraft.energy.EnergyText;
import dev.hemicraft.energy.generator.CreativeGeneratorBlock;
import dev.hemicraft.client.screen.FilterScreen;
import dev.hemicraft.client.screen.MachineScreen;
import dev.hemicraft.machine.SettingsCardItem;
import dev.hemicraft.machine.MachineSides;
import dev.hemicraft.machine.MachineText;
import dev.hemicraft.machine.ProcessingMachineBlockEntity;
import dev.hemicraft.machine.UpgradeItem;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricLanguageProvider;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.HolderLookup;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/** en_us from the names stored with each registered block and item. */
public final class HCLanguageProvider extends FabricLanguageProvider {
	public HCLanguageProvider(FabricPackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
		super(output, "en_us", registries);
	}

	@Override
	public void generateTranslations(HolderLookup.Provider registries, TranslationBuilder builder) {
		Reg.blocks().values().forEach(info -> builder.add(info.block(), info.names()));
		Reg.items().values().forEach(info -> builder.add(info.item(), info.names()));
		for (Tab tab : Tab.values()) {
			builder.add(CreativeTabs.translationKey(tab), tab.names());
		}
		for (dev.hemicraft.backpack.BackpackModule module : dev.hemicraft.backpack.BackpackModule.values()) {
			builder.add(module.tooltipKey(), module.tooltip());
		}
		TEXTS.forEach(builder::add);
		for (MachineSounds.Kind sound : MachineSounds.Kind.values()) {
			builder.add(sound.subtitleKey(), sound.subtitle);
		}
		for (ModSettings.Section section : ModSettings.SECTIONS) {
			builder.add(section.key(), section.name());
			for (ModSettings.Switch option : section.switches()) {
				builder.add(option.key(), option.name());
				builder.add(option.aboutKey(), option.about());
			}
		}
		for (HCAdvancements.Step step : HCAdvancements.STEPS) {
			builder.add(step.key() + ".title", step.title());
			builder.add(step.key() + ".description", step.text());
		}
		Set<String> fabricKeys = fabricTagKeys();
		for (TagKey<Item> tag : HCTagProviders.itemTagIds()) {
			String key = tagKey(tag);
			if (!fabricKeys.contains(key)) {
				builder.add(key, tagName(tag));
			}
		}
	}

	/** Tooltips, screen labels and messages. */
	private static final Map<String, String> TEXTS = Map.ofEntries(
		Map.entry("biome.hemicraft.oil_barrens", "Oil Barrens"),
		Map.entry(WirelessTerminalItem.LINKED, "Linked to this terminal"),
		Map.entry(WirelessTerminalItem.NOT_LINKED, "Use it on a storage terminal first"),
		Map.entry(WirelessTerminalItem.OUT_OF_RANGE, "The terminal is not within 64 blocks"),
		Map.entry(WirelessTerminalItem.EMPTY, "Not enough charge"),
		Map.entry(WirelessTerminalItem.LINK_TOOLTIP, "Terminal at %s, %s, %s"),
		Map.entry(MiningLaserItem.EMPTY, "Not enough charge"),
		Map.entry(WindMeterItem.EMPTY, "Not enough charge"),
		Map.entry(WindMeterItem.READING, "A wind mill at height %s would make %s now"),
		Map.entry(TerminalScreen.TEXT + "search", "Search"),
		Map.entry(TerminalScreen.TEXT + "search_tooltip", "@ in front of a word asks for a mod. Right-click to clear."),
		Map.entry(TerminalScreen.TEXT + "by_name", "By name"),
		Map.entry(TerminalScreen.TEXT + "by_amount", "By count"),
		Map.entry(TerminalScreen.TEXT + "clear", "Put everything away"),
		Map.entry(TerminalScreen.TEXT + "stored", "Stored: %s"),
		Map.entry(TerminalScreen.TEXT + "craft", "Ctrl+click: have one crafted, Ctrl+Shift+click: a stack"),
		Map.entry(TerminalScreen.TEXT + "craft_only", "Not stored. Click: have one crafted, Shift+click: a stack"),
		Map.entry(TerminalScreen.TEXT + "jobs", "Crafting: %s"),
		Map.entry(dev.hemicraft.logistics.terminal.TerminalBlockEntity.MESSAGE + "crafting", "Crafting %s %s"),
		Map.entry(dev.hemicraft.logistics.terminal.TerminalBlockEntity.MESSAGE + "missing", "Cannot craft, missing: %s"),
		Map.entry(dev.hemicraft.logistics.terminal.TerminalBlockEntity.MESSAGE + "busy", "The terminal has too many crafts queued"),
		Map.entry(TerminalScreen.TEXT + "alone", "Place it next to chests, crates or an item pipe that leads to them."),
		Map.entry(TerminalRecipes.MISSING, "Not all ingredients are in the network or your inventory."),
		Map.entry(EnergyMonitorScreen.TEXT + "hours", "Last 2 h"),
		Map.entry(EnergyMonitorScreen.TEXT + "minutes", "Last 2 min"),
		Map.entry(EnergyMonitorScreen.TEXT + "produced", "Made: %s"),
		Map.entry(EnergyMonitorScreen.TEXT + "consumed", "Used: %s"),
		Map.entry(EnergyMonitorScreen.TEXT + "stored", "Stored: %s %%"),
		Map.entry(EnergyMonitorScreen.TEXT + "alone", "Place it next to a cable or an energy storage block."),
		Map.entry(EnergyMonitorScreen.TEXT + "no_storage", "No energy storage blocks"),
		Map.entry(EnergyMonitorScreen.TEXT + "steady", "The stored energy does not change."),
		Map.entry(EnergyMonitorScreen.TEXT + "full", "Full in %s"),
		Map.entry(EnergyMonitorScreen.TEXT + "empty", "Empty in %s"),
		Map.entry(EnergyMonitorScreen.TEXT + "ago", "%s ago"),
		Map.entry(EnergyMonitorScreen.TEXT + "time.seconds", "%s s"),
		Map.entry(EnergyMonitorScreen.TEXT + "time.minutes", "%s min"),
		Map.entry(EnergyMonitorScreen.TEXT + "time.hours", "%s h"),
		Map.entry(PlantBlock.NO_CORE, "Put a macerator, compressor, extractor, electric furnace or recycler behind it"),
		Map.entry(PlantBlock.MISSING, "Missing: %s x %s"),
		Map.entry(PlantBlock.COMPLETE, "The plant is complete"),
		Map.entry(EnergyText.STORED, "%s EU"),
		Map.entry(EnergyText.STORED_OF, "%s / %s EU"),
		Map.entry(EnergyText.TIER, "Tier %s (%s EU/t)"),
		Map.entry(EnergyText.RATE, "%s EU/t"),
		Map.entry(EnergyText.HEAT, "%s °C"),
		Map.entry(dev.hemicraft.client.screen.MachineScreen.REACTOR_HEAT, "Hull %s %%"),
		Map.entry(dev.hemicraft.logistics.quarry.LandmarkBlock.FOUND, "Quarry area %s × %s"),
		Map.entry(dev.hemicraft.logistics.quarry.LandmarkBlock.MISSING,
			"Needs two more survey markers in an L, within %s blocks"),
		Map.entry(EnergyText.STEP_UP, "Step up"),
		Map.entry(EnergyText.STEP_DOWN, "Step down"),
		Map.entry(CreativeGeneratorBlock.TIER_MESSAGE, "Output: %s (%s EU/t)"),
		Map.entry("config.jade.plugin_hemicraft.machine", "HeMiCraft machines"),
		Map.entry(MachineText.REDSTONE_MODE, "Redstone: %s"),
		Map.entry(MachineText.FILLER_PATTERN, "Pattern: %s"),
		Map.entry(MachineSides.TEXT, "%s: %s"),
		Map.entry(MachineScreen.OVERVOLTAGE, "Voltage too high"),
		Map.entry(MachineScreen.OVERVOLTAGE_HELP, "Takes %s, at most %s EU/t. Add a transformer."),
		Map.entry(ModSettings.OVERVOLTAGE + ".switch_off", "Machine Stops"),
		Map.entry(SettingsCardItem.TEXT + "copied", "Settings copied"),
		Map.entry(SettingsCardItem.TEXT + "pasted", "Settings applied"),
		Map.entry(SettingsCardItem.TEXT + "empty", "The card is empty. Sneak and right-click a block to copy its settings."),
		Map.entry(SettingsCardItem.TEXT + "other", "These settings belong to another kind of block"),
		Map.entry(SettingsCardItem.TEXT + "from", "From: %s"),
		Map.entry(FilterScreen.SIDE + "down", "Below"),
		Map.entry(FilterScreen.SIDE + "up", "Above"),
		Map.entry(FilterScreen.SIDE + "north", "North"),
		Map.entry(FilterScreen.SIDE + "south", "South"),
		Map.entry(FilterScreen.SIDE + "west", "West"),
		Map.entry(FilterScreen.SIDE + "east", "East"),
		Map.entry(MachineScreen.SIDES, "Sides for items"),
		Map.entry(MachineSides.Side.FRONT.key(), "Front"),
		Map.entry(MachineSides.Side.BACK.key(), "Back"),
		Map.entry(MachineSides.Side.LEFT.key(), "Left"),
		Map.entry(MachineSides.Side.RIGHT.key(), "Right"),
		Map.entry(MachineSides.Side.TOP.key(), "Top"),
		Map.entry(MachineSides.Side.BOTTOM.key(), "Bottom"),
		Map.entry(MachineSides.Mode.BOTH.key(), "in and out"),
		Map.entry(MachineSides.Mode.INPUT.key(), "only in"),
		Map.entry(MachineSides.Mode.OUTPUT.key(), "only out"),
		Map.entry(MachineSides.Mode.CLOSED.key(), "closed"),
		Map.entry(dev.hemicraft.village.Engineer.NAME, "Engineer"),
		Map.entry("guide.hemicraft.recipes", "Recipes"),
		Map.entry("guide.hemicraft.uses", "Uses"),
		Map.entry("guide.hemicraft.search", "Search items"),
		Map.entry("guide.hemicraft.no_recipe", "Nothing to show here."),
		Map.entry("guide.hemicraft.recipe_hint",
			"Click an item to see how it is made, right-click to see what it is used for. Search finds the items of every mod."),
		Map.entry("guide.hemicraft.seconds", "%s s"),
		Map.entry(dev.hemicraft.guide.GuideContent.TITLE, "Engineer's Manual"),
		Map.entry("guide.hemicraft.category.basics", "Getting Started"),
		Map.entry("guide.hemicraft.category.energy", "Energy"),
		Map.entry("guide.hemicraft.category.machines", "Machines"),
		Map.entry("guide.hemicraft.category.logistics", "Logistics"),
		Map.entry("guide.hemicraft.category.redstone", "Redstone"),
		Map.entry("guide.hemicraft.category.tools", "Tools & Armour"),
		Map.entry("guide.hemicraft.category.advanced", "Advanced"),
		Map.entry("gui.hemicraft.filler.pattern.fill", "Fill"),
		Map.entry("gui.hemicraft.filler.pattern.clear", "Clear"),
		Map.entry("gui.hemicraft.filler.pattern.box", "Box"),
		Map.entry("gui.hemicraft.filler.pattern.frame", "Frame"),
		Map.entry("gui.hemicraft.filler.pattern.pyramid", "Pyramid"),
		Map.entry("gui.hemicraft.filler.pattern.flatten", "Flatten"),
		Map.entry(MachineText.RECIPE_ENERGY, "%s EU in %s s"),
		Map.entry(MachineText.CHANCE, "%s%% chance"),
		Map.entry(MachineText.categoryKey("macerating"), "Macerating"),
		Map.entry(MachineText.categoryKey("extracting"), "Extracting"),
		Map.entry(MachineText.categoryKey("compressing"), "Compressing"),
		Map.entry(MachineText.categoryKey("ore_washing"), "Ore Washing"),
		Map.entry(MachineText.categoryKey("thermal_centrifuging"), "Thermal Centrifuging"),
		Map.entry(MachineText.categoryKey("canning"), "Canning"),
		Map.entry(MachineText.categoryKey("recycling"), "Recycling"),
		Map.entry(MachineText.categoryKey("refining"), "Refining"),
		Map.entry(MachineText.categoryKey("combustion"), "Semifluid Generator Fuel"),
		Map.entry(MachineText.categoryKey("geothermal"), "Geothermal Generator"),
		Map.entry(MachineText.categoryKey("mass_fabrication"), "Mass Fabrication"),
		Map.entry(ExtraRecipeViews.FUEL_NOTE, "%s EU/t for %s s (%s EU)"),
		Map.entry(ExtraRecipeViews.RECYCLING_NOTE, "Any item; %s%% chance of scrap"),
		Map.entry(ExtraRecipeViews.MATTER_NOTE, "%s EU per UU-Matter"),
		Map.entry(ExtraRecipeViews.AMPLIFIER_TOOLTIP, "Optional amplifier: scrap %s, scrap box %s points"),
		Map.entry(ExtraRecipeViews.INFO + "sticky_resin", "Right-click a resin spot on a natural rubber log with a treetap (or electric treetap). Spots refill over time. Rubber trees are common in swamps and rare in forests and taigas."),
		Map.entry("key.category.hemicraft.map", "HeMiCraft: Map"),
		Map.entry(MapText.KEY_MAP, "Open World Map"),
		Map.entry(MapText.KEY_WAYPOINT, "New Waypoint"),
		Map.entry(MapText.KEY_ZOOM_IN, "Minimap Zoom In"),
		Map.entry(MapText.KEY_ZOOM_OUT, "Minimap Zoom Out"),
		Map.entry(MapText.KEY_TOGGLE, "Show or Hide Minimap"),
		Map.entry(ModSettings.TITLE, "HeMiCraft Settings"),
		Map.entry(ModSettings.SIZE, "Minimap Size"),
		Map.entry(ModSettings.PIXELS, "%s px"),
		Map.entry(ModSettings.ZOOM, "Minimap Zoom"),
		Map.entry(ModSettings.OVERVOLTAGE, "Too Much Voltage"),
		Map.entry(ModSettings.OVERVOLTAGE + ".about", "What happens to a machine that gets more voltage than it can take."),
		Map.entry(ModSettings.OVERVOLTAGE + ".explode", "Explodes"),
		Map.entry(ModSettings.OVERVOLTAGE + ".burn_out", "Burns out"),
		Map.entry(ModSettings.OVERVOLTAGE + ".ignore", "Nothing"),
		Map.entry(ModSettings.POWER, "Explosion Power"),
		Map.entry(ModSettings.POWER + ".about", "How far an exploding machine destroys its surroundings; 0 destroys only the machine."),
		Map.entry(MapText.TITLE, "World Map"),
		Map.entry(MapText.HELP, "Drag: move  Scroll: zoom  Right-click: menu"),
		Map.entry(MapText.SETTINGS, "Map Settings"),
		Map.entry(MapText.COORDINATES, "Coordinates"),
		Map.entry(MapText.COORDINATES + ".tooltip", "Your position below the minimap."),
		Map.entry(MapText.BIOME, "Biome"),
		Map.entry(MapText.BIOME + ".tooltip", "The biome you are in, below the minimap."),
		Map.entry(MapText.MINIMAP_WAYPOINTS, "Waypoints on Minimap"),
		Map.entry(MapText.MINIMAP_WAYPOINTS + ".tooltip", "Waypoints on the minimap; those out of reach sit on its edge."),
		Map.entry(MapText.DEATHS, "Death Marker"),
		Map.entry(MapText.DEATHS + ".tooltip", "Mark the place where you last died."),
		Map.entry(MapText.AVATARS, "Faces"),
		Map.entry(MapText.AVATARS + ".tooltip", "Faces of players and spawn egg icons of creatures on the minimap instead of dots."),
		Map.entry(MapText.GRID, "Chunk Grid"),
		Map.entry(MapText.GRID + ".tooltip", "Lines between chunks on this map."),
		Map.entry(MapText.DISTANCES, "All Distances"),
		Map.entry(MapText.DISTANCES + ".tooltip", "Name and distance of every waypoint in the world, not only the one you look at."),
		Map.entry(MapText.CAVE_SWITCH, "Cave Map"),
		Map.entry(MapText.CAVE_SWITCH + ".tooltip", "The minimap shows the tunnels around you when you are under a roof."),
		Map.entry(MapText.ADD_HERE, "Add Waypoint Here"),
		Map.entry(MapText.EDIT, "Edit Waypoint"),
		Map.entry(MapText.TELEPORT, "Teleport Here"),
		Map.entry(MapText.TELEPORT_WAYPOINT, "Teleport to Waypoint"),
		Map.entry(MapText.HIDE, "Hide Waypoint"),
		Map.entry(MapText.REMOVE, "Delete Waypoint"),
		Map.entry(MapText.CENTER, "Center Here"),
		Map.entry(MapText.TARGET, "Set Destination"),
		Map.entry(MapText.TARGET_NAME, "Destination"),
		Map.entry(MapText.RADAR_PLAYERS, "Players"),
		Map.entry(MapText.RADAR_PLAYERS + ".tooltip", "Other players among the dots (white)."),
		Map.entry(MapText.RADAR_HOSTILE, "Monsters"),
		Map.entry(MapText.RADAR_HOSTILE + ".tooltip", "Monsters among the dots (red)."),
		Map.entry(MapText.RADAR_PASSIVE, "Animals"),
		Map.entry(MapText.RADAR_PASSIVE + ".tooltip", "Animals, villagers and other peaceful creatures among the dots (green)."),
		Map.entry(MapText.RADAR_ON_MAP, "Creatures on Map"),
		Map.entry(MapText.RADAR_ON_MAP + ".tooltip", "The same dots on this map, where the game knows of them."),
		Map.entry(MapText.CLOCK, "Clock"),
		Map.entry(MapText.CLOCK + ".tooltip", "The time of day below the minimap."),
		Map.entry(MapText.SLIME, "Slime Chunks"),
		Map.entry(MapText.SLIME + ".tooltip", "Chunks where slimes spawn underground, in green. Only in single player, where the seed is known."),
		Map.entry(MapText.SIZE, "Minimap Size: %s"),
		Map.entry(MapText.SIZE + ".tooltip", "Steps through four sizes of the minimap."),
		Map.entry(MapText.LIST, "Waypoints"),
		Map.entry(MapText.LIST_TITLE, "Waypoints"),
		Map.entry(MapText.LIST_EMPTY, "No waypoints here yet. Right-click the map or press the waypoint key."),
		Map.entry(MapText.LIST_SHOW, "Show"),
		Map.entry(MapText.LIST_HIDE, "Hide"),
		Map.entry(MapText.LIST_FIND, "Find"),
		Map.entry(MapText.LIST_EDIT, "Edit"),
		Map.entry(MapText.LIST_DELETE, "Delete"),
		Map.entry(MapText.LIST_PAGE, "Page %s of %s"),
		Map.entry(MapText.HERE, "Find Me"),
		Map.entry(MapText.SURFACE, "Surface"),
		Map.entry(MapText.CAVES, "Caves"),
		Map.entry(MapText.MINIMAP, "Minimap"),
		Map.entry(MapText.MINIMAP + ".tooltip", "Show the minimap. Green means on."),
		Map.entry(MapText.ROTATE, "Turning Minimap"),
		Map.entry(MapText.ROTATE + ".tooltip", "Turn the minimap with you instead of keeping north up."),
		Map.entry(MapText.RADAR, "Creatures"),
		Map.entry(MapText.RADAR + ".tooltip", "Dots for players and creatures: white players, green animals, red monsters."),
		Map.entry(MapText.MARKERS, "Waypoints in World"),
		Map.entry(MapText.MARKERS + ".tooltip", "Show waypoints in the world."),
		Map.entry(MapText.MACHINES, "Machines"),
		Map.entry(MapText.MACHINES + ".tooltip", "Show quarries, reactors and other large machines you have seen."),
		Map.entry(dev.hemicraft.client.screen.MachineScreen.RECIPES, "Show recipes"),
		Map.entry(MapText.SIDE, "Minimap on the Right"),
		Map.entry(MapText.SIDE + ".tooltip", "Put the minimap in the right corner."),
		Map.entry(MapText.WAYPOINT, "Waypoint"),
		Map.entry(MapText.NAME, "Name"),
		Map.entry(MapText.POSITION, "Position (x y z)"),
		Map.entry(MapText.COLOR, "Colour"),
		Map.entry(MapText.VISIBLE, "Visible: %s"),
		Map.entry(MapText.DELETE, "Delete"),
		Map.entry(MapText.DEATH, "Last Death"),
		Map.entry(MapText.DEFAULT_NAME, "Waypoint %s"),
		Map.entry(MapText.DISTANCE, "%s (%s m)"),
		Map.entry("key.hemicraft.backpack", "Open Backpack"),
		Map.entry("pack.hemicraft.classic_caves", "HeMiCraft: classic caves"),
		Map.entry("pack.hemicraft.classic_caves.description", "Tunnels to explore instead of huge caverns"),
		Map.entry(ExtraRecipeViews.INFO + "rubber_sapling", "Dropped by rubber tree leaves."),
		Map.entry(ExtraRecipeViews.INFO + "oil", "A small black pool on land marks an oil deposit: a column leads down to a large underground pocket. Pump it with a pump, or scoop it with a bucket."),
		Map.entry(ExtraRecipeViews.INFO + "marble", "Found underground in veins and in large marble caves."),
		Map.entry(ExtraRecipeViews.INFO + "scrap", "Comes out of the recycler. Amplifies the mass fabricator; nine make a scrap box."),
		Map.entry(ExtraRecipeViews.INFO + "scrap_box", "Right-click to get a random item."),
		Map.entry(ExtraRecipeViews.INFO + "uu_matter", "Made by the mass fabricator from energy alone; scrap speeds it up. Crafts into ores and rare materials."),
		Map.entry(ExtraRecipeViews.INFO + "iridium_ore", "Crafted from UU-Matter."),
		Map.entry(ExtraRecipeViews.INFO + "filled_tin_can", "Made in the canning machine. A worn and charged quantum helmet eats cans from your inventory automatically."),
		Map.entry(ExtraRecipeViews.INFO + "facade", "Right-click a pipe side to fit it; sneak-right-click with an empty hand to take it off. Craft from any plain full block and a tin item pipe."),
		Map.entry(ExtraRecipeViews.INFO + "paintbrush", "Dip it in dye by crafting. Painted item pipes connect only to pipes of the same colour or unpainted ones."),
		Map.entry(MachineText.redstoneModeKey(ProcessingMachineBlockEntity.RedstoneMode.IGNORE),
			"always works"),
		Map.entry(MachineText.redstoneModeKey(ProcessingMachineBlockEntity.RedstoneMode.HIGH),
			"works with a signal"),
		Map.entry(MachineText.redstoneModeKey(ProcessingMachineBlockEntity.RedstoneMode.LOW),
			"works without a signal"),
		Map.entry(MachineText.HEAT, "Heat: %s%%"),
		Map.entry(UpgradeItem.tooltipKey(UpgradeItem.Type.OVERCLOCKER),
			"Work time ×0.7, energy per operation ×1.6"),
		Map.entry(UpgradeItem.tooltipKey(UpgradeItem.Type.TRANSFORMER),
			"Accepts one voltage tier higher"),
		Map.entry(UpgradeItem.tooltipKey(UpgradeItem.Type.ENERGY_STORAGE),
			"+10 000 EU of internal storage"),
		Map.entry(UpgradeItem.tooltipKey(UpgradeItem.Type.EJECTOR),
			"Pushes outputs into adjacent inventories"),
		Map.entry(UpgradeItem.tooltipKey(UpgradeItem.Type.PULLING),
			"Pulls inputs from adjacent inventories"),
		Map.entry("tag.item.hemicraft.recycler_blacklist", "Recycler Blacklist"),
		Map.entry("tag.item.hemicraft.canning_blacklist", "Canning Blacklist"),
		Map.entry("message.hemicraft.scanner.found", "%s ore blocks below you (%sx%s column):"),
		Map.entry("message.hemicraft.scanner.none", "No ore below you (%sx%s column)."),
		Map.entry("message.hemicraft.scanner.entry", "  %s× %s"),
		Map.entry("message.hemicraft.scanner.empty", "Scanner is out of energy"),
		Map.entry("message.hemicraft.armor.night_vision.on", "Night vision on"),
		Map.entry("message.hemicraft.armor.night_vision.off", "Night vision off"),
		Map.entry("message.hemicraft.nano_saber.on", "Blade on"),
		Map.entry("message.hemicraft.nano_saber.off", "Blade off"),
		Map.entry("message.hemicraft.nano_saber.empty", "Not enough energy"),
		Map.entry("message.hemicraft.pipe_gate.sensor", "Pipe gate: sensor (signal while carrying)"),
		Map.entry("message.hemicraft.transmitter.stored", "Teleporter at %s %s %s stored; use on a second one to link"),
		Map.entry("message.hemicraft.transmitter.linked", "Teleporters linked: %s %s %s <-> %s %s %s"),
		Map.entry("message.hemicraft.transmitter.cleared", "Transmitter cleared"),
		Map.entry("message.hemicraft.pipe_gate.valve", "Pipe gate: valve (closed while powered)"),
		Map.entry("message.hemicraft.pipe_gate.none", "Pipe gate removed"),
		Map.entry("item.hemicraft.facade.of", "Cover Plate (%s)"),
		Map.entry("item.hemicraft.paintbrush.colored", "Paintbrush (%s)"),
		Map.entry("gate.hemicraft.inputs", "Inputs: %s"),
		Map.entry("gate.hemicraft.outputs", "Outputs: %s"),
		Map.entry("gate.hemicraft.delay", "Delay: %s"),
		Map.entry("gate.hemicraft.interval", "Interval: %s"),
		Map.entry("gate.hemicraft.max", "Maximum: %s"),
		Map.entry("gate.hemicraft.seconds", "%s s"),
		Map.entry("gate.hemicraft.light.0", "Measures daylight"),
		Map.entry("gate.hemicraft.light.1", "Measures block light"),
		Map.entry("gate.hemicraft.light.2", "Measures all light"),
		Map.entry("gate.hemicraft.comparator.0", "Compare mode"),
		Map.entry("gate.hemicraft.comparator.1", "Subtract mode"),
		Map.entry("gate.hemicraft.mirrored.0", "Normal"),
		Map.entry("gate.hemicraft.mirrored.1", "Mirrored"),
		Map.entry("gate.hemicraft.side.front", "front"),
		Map.entry("gate.hemicraft.side.right", "right"),
		Map.entry("gate.hemicraft.side.back", "back"),
		Map.entry("gate.hemicraft.side.left", "left"),
		Map.entry(dev.hemicraft.redstone.tool.MultimeterItem.WIRE, "Wire strength: %s / 255"),
		Map.entry(dev.hemicraft.redstone.tool.MultimeterItem.BUNDLED, "Channels on: %s"),
		Map.entry(dev.hemicraft.redstone.tool.MultimeterItem.GATE, "In: %s | Out: %s"),
		Map.entry(dev.hemicraft.redstone.tool.MultimeterItem.BLOCK, "Redstone power: %s"),
		Map.entry(dev.hemicraft.redstone.tool.MultimeterItem.CABLE, "%s: up to %s EU/t, loses %s EU per block"),
		Map.entry(dev.hemicraft.redstone.tool.MultimeterItem.MACHINE, "Stored %s / %s EU"),
		Map.entry(dev.hemicraft.redstone.tool.MultimeterItem.CORE, "; control core %s"),
		Map.entry(dev.hemicraft.redstone.tool.MultimeterItem.LISTENS, "; %s"),
		Map.entry(dev.hemicraft.logistics.pipe.PaintbrushItem.CHANNEL, "Listens to control channel %s"),
		Map.entry(dev.hemicraft.logistics.pipe.PaintbrushItem.ANY_CHANNEL, "Listens to any signal"),
		Map.entry(dev.hemicraft.redstone.tool.MultimeterItem.GRID, " | grid makes %s, uses %s"),
		Map.entry(dev.hemicraft.core.item.LegacyItem.TOOLTIP, "No longer made: the %s does this now"),
		Map.entry(dev.hemicraft.redstone.lamp.LampBlock.LEGACY, "No longer made: lights only with a signal, like a lamp"));

	/** Same key format as Fabric's convention tag translations: {@code tag.item.c.ingots.tin}. */
	static String tagKey(TagKey<Item> tag) {
		return "tag.item." + tag.location().getNamespace() + "." + tag.location().getPath().replace('/', '.');
	}

	/** Keys Fabric already translates (we must not override them). */
	private Set<String> fabricTagKeys() {
		String path = "/assets/fabric-convention-tags-v2/lang/en_us.json";
		try (InputStream in = HCLanguageProvider.class.getResourceAsStream(path)) {
			if (in == null) {
				return Set.of();
			}
			JsonObject json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			return json.keySet();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/** Tags without a material suffix (Fabric covers some of them in English only). */
	private static final Map<String, String> GENERAL = Map.ofEntries(
		Map.entry("ingots", "Ingots"),
		Map.entry("nuggets", "Nuggets"),
		Map.entry("raw_materials", "Raw Materials"),
		Map.entry("dusts", "Dusts"),
		Map.entry("gems", "Gems"),
		Map.entry("ores", "Ores"),
		Map.entry("storage_blocks", "Storage Blocks"),
		Map.entry("plates", "Plates"),
		Map.entry("gears", "Gears"),
		Map.entry("crystal_gems", "Crystal Gems"), Map.entry("silicon", "Silicon"),
		Map.entry("rubbers", "Rubbers"),
		Map.entry("rubber_logs", "Rubber Logs"));

	private static final Map<String, String> CATEGORIES = Map.of(
		"ingots", "%s Ingots",
		"nuggets", "%s Nuggets",
		"raw_materials", "Raw %s",
		"dusts", "%s Dusts",
		"plates", "%s Plates",
		"gears", "%s Gears",
		"gems", "%s Gems",
		"ores", "%s Ores",
		"storage_blocks", "%s Storage Blocks");

	private static final Map<String, String> MATERIALS = Map.ofEntries(
		Map.entry("tin", "Tin"),
		Map.entry("silver", "Silver"),
		Map.entry("lead", "Lead"),
		Map.entry("uranium", "Uranium"),
		Map.entry("bronze", "Bronze"),
		Map.entry("refined_iron", "Refined Iron"),
		Map.entry("copper", "Copper"),
		Map.entry("iron", "Iron"),
		Map.entry("gold", "Gold"),
		Map.entry("ruby", "Ruby"),
		Map.entry("sapphire", "Sapphire"),
		Map.entry("peridot", "Peridot"),
		Map.entry("electrotine", "Electrotine"),
		Map.entry("electrotine_alloy", "Electrotine Alloy"),
		Map.entry("red_alloy", "Red Alloy"),
		Map.entry("coal", "Coal"),
		Map.entry("diamond", "Diamond"),
		Map.entry("sulfur", "Sulfur"),
		Map.entry("obsidian", "Obsidian"),
		Map.entry("lapis", "Lapis Lazuli"),
		Map.entry("wooden", "Wooden"),
		Map.entry("stone", "Stone"));

	/** Builds a display name such as "Tin Ingots"; fails datagen for an unknown tag. */
	static String tagName(TagKey<Item> tag) {
		String path = tag.location().getPath();
		int slash = path.indexOf('/');
		if (slash < 0) {
			return require(GENERAL.get(path), tag);
		}
		String category = require(CATEGORIES.get(path.substring(0, slash)), tag);
		String material = path.substring(slash + 1);
		boolean raw = material.startsWith("raw_");
		String name = require(MATERIALS.get(raw ? material.substring(4) : material), tag);
		String en = raw ? "Raw " + name : name;
		return category.formatted(en);
	}

	private static String require(String names, TagKey<Item> tag) {
		if (names == null) {
			throw new IllegalStateException("No translation rule for item tag " + tag.location());
		}
		return names;
	}
}

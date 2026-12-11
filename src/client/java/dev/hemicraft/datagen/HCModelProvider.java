package dev.hemicraft.datagen;

import dev.hemicraft.logistics.LogisticsContent;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.renderer.item.SelectItemModel;
import net.minecraft.client.renderer.item.properties.select.ComponentContents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import dev.hemicraft.core.registry.Reg;
import dev.hemicraft.materials.GemSet;
import dev.hemicraft.materials.Materials;
import dev.hemicraft.materials.MetalSet;
import dev.hemicraft.materials.Resin;
import dev.hemicraft.materials.RubberLogBlock;
import dev.hemicraft.materials.RubberWood;
import net.fabricmc.fabric.api.client.datagen.v1.provider.FabricModelProvider;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.data.models.model.TexturedModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.util.CommonColors;

/** Block states, block models and item models. Simple content is driven by the {@link Reg} model hints. */
public final class HCModelProvider extends FabricModelProvider {
	public HCModelProvider(FabricPackOutput output) {
		super(output);
	}

	@Override
	public void generateBlockStateModels(BlockModelGenerators gen) {
		for (Map.Entry<Block, Reg.BlockInfo> entry : Reg.blocks().entrySet()) {
			if (entry.getValue().model() == Reg.BlockModel.CUBE) {
				gen.createTrivialCube(entry.getKey());
			}
		}
		for (Block ore : ores()) {
			gen.createTrivialCube(ore);
		}

		rubberLog(gen);
		gen.woodProvider(Materials.RUBBER_LOG).wood(Materials.RUBBER_WOOD);
		gen.woodProvider(RubberWood.STRIPPED_LOG).logWithHorizontal(RubberWood.STRIPPED_LOG).wood(RubberWood.STRIPPED_WOOD);
		gen.family(Materials.RUBBER_PLANKS).stairs(Materials.RUBBER_STAIRS).slab(Materials.RUBBER_SLAB).fence(RubberWood.FENCE)
			.fenceGate(RubberWood.FENCE_GATE).button(RubberWood.BUTTON).pressurePlate(RubberWood.PRESSURE_PLATE);
		gen.createDoor(RubberWood.DOOR);
		gen.createOrientableTrapdoor(RubberWood.TRAPDOOR);
		gen.createShelf(RubberWood.SHELF, RubberWood.STRIPPED_LOG);
		gen.createTintedLeaves(Materials.RUBBER_LEAVES, TexturedModel.LEAVES, net.minecraft.world.level.FoliageColor.FOLIAGE_DEFAULT);
		gen.createPlantWithDefaultItem(Materials.RUBBER_SAPLING, RubberWood.POTTED_SAPLING, BlockModelGenerators.PlantType.NOT_TINTED);

		gen.family(Materials.MARBLE).stairs(Materials.MARBLE_STAIRS).slab(Materials.MARBLE_SLAB).wall(Materials.MARBLE_WALL);
		gen.family(Materials.MARBLE_BRICKS).stairs(Materials.MARBLE_BRICK_STAIRS).slab(Materials.MARBLE_BRICK_SLAB)
			.wall(Materials.MARBLE_BRICK_WALL);
		for (Materials.StoneSet set : Materials.blockSets()) {
			gen.family(set.base).stairs(set.stairs).slab(set.slab).wall(set.wall);
		}

		EnergyModels.generate(gen);
	}

	/**
	 * Rubber log: plain column when it has no resin spot; otherwise a cube whose north face shows the spot,
	 * rotated to the spot's facing (spots only exist on naturally generated, vertical logs).
	 */
	private static void rubberLog(BlockModelGenerators gen) {
		Block log = Materials.RUBBER_LOG;
		TextureMapping column = TextureMapping.logColumn(log);
		net.minecraft.resources.Identifier verticalModel = ModelTemplates.CUBE_COLUMN.create(log, column, gen.modelOutput);
		MultiVariant vertical = BlockModelGenerators.plainVariant(verticalModel);
		MultiVariant horizontal = BlockModelGenerators.plainVariant(ModelTemplates.CUBE_COLUMN_HORIZONTAL.create(log, column, gen.modelOutput));
		MultiVariant wet = BlockModelGenerators.plainVariant(resinModel(gen, log, "_resin_wet"));
		MultiVariant dry = BlockModelGenerators.plainVariant(resinModel(gen, log, "_resin_dry"));
		gen.blockStateOutput.accept(MultiVariantGenerator.dispatch(log).with(
			PropertyDispatch.initial(RubberLogBlock.AXIS, RubberLogBlock.RESIN, RubberLogBlock.FACING).generate((axis, resin, facing) -> {
				// branches keep a resin state they cannot show
				if (resin == Resin.NONE || axis != net.minecraft.core.Direction.Axis.Y) {
					return switch (axis) {
						case Y -> vertical;
						case X -> horizontal.with(BlockModelGenerators.X_ROT_90).with(BlockModelGenerators.Y_ROT_90);
						case Z -> horizontal.with(BlockModelGenerators.X_ROT_90);
					};
				}
				MultiVariant spot = resin == Resin.WET ? wet : dry;
				return switch (facing) {
					case EAST -> spot.with(BlockModelGenerators.Y_ROT_90);
					case SOUTH -> spot.with(BlockModelGenerators.Y_ROT_180);
					case WEST -> spot.with(BlockModelGenerators.Y_ROT_270);
					default -> spot;
				};
			})));
		gen.registerSimpleItemModel(log, verticalModel);
	}

	private static net.minecraft.resources.Identifier resinModel(BlockModelGenerators gen, Block log, String suffix) {
		Material side = TextureMapping.getBlockTexture(log);
		Material top = TextureMapping.getBlockTexture(log, "_top");
		TextureMapping mapping = new TextureMapping()
			.put(TextureSlot.PARTICLE, side)
			.put(TextureSlot.NORTH, TextureMapping.getBlockTexture(log, suffix))
			.put(TextureSlot.SOUTH, side)
			.put(TextureSlot.EAST, side)
			.put(TextureSlot.WEST, side)
			.put(TextureSlot.UP, top)
			.put(TextureSlot.DOWN, top);
		return ModelTemplates.CUBE.createWithSuffix(log, suffix, mapping, gen.modelOutput);
	}

	static List<Block> ores() {
		List<Block> ores = new ArrayList<>();
		for (MetalSet set : MetalSet.all()) {
			if (set.ore != null) {
				ores.add(set.ore);
				ores.add(set.deepslateOre);
			}
		}
		for (GemSet set : GemSet.all()) {
			ores.add(set.ore);
			ores.add(set.deepslateOre);
		}
		ores.add(Materials.ELECTROTINE_ORE);
		ores.add(Materials.DEEPSLATE_ELECTROTINE_ORE);
		return ores;
	}

	@Override
	public void generateItemModels(ItemModelGenerators gen) {
		for (Map.Entry<Item, Reg.ItemInfo> entry : Reg.items().entrySet()) {
			switch (entry.getValue().model()) {
				case FLAT -> gen.generateFlatItem(entry.getKey(), ModelTemplates.FLAT_ITEM);
				case HANDHELD -> gen.generateFlatItem(entry.getKey(), ModelTemplates.FLAT_HANDHELD_ITEM);
				case CUSTOM -> {
				}
			}
		}
		gen.generateFlatItem(LogisticsContent.FACADE, ModelTemplates.FLAT_ITEM);
		paintbrush(gen);
	}

	/** Clean brush: one layer; dipped brush: a paint layer on top, tinted to the dye colour (ADR-0034). */
	private static void paintbrush(ItemModelGenerators gen) {
		Item brush = LogisticsContent.PAINTBRUSH;
		Identifier clean = ModelTemplates.FLAT_HANDHELD_ITEM.create(brush, TextureMapping.layer0(brush), gen.modelOutput);
		Identifier painted = ModelTemplates.TWO_LAYERED_ITEM.create(net.minecraft.client.data.models.model.ModelLocationUtils.getModelLocation(brush, "_painted"),
			TextureMapping.layered(TextureMapping.getItemTexture(brush), TextureMapping.getItemTexture(brush, "_paint")), gen.modelOutput);
		List<SelectItemModel.SwitchCase<DyeColor>> cases = new ArrayList<>();
		for (DyeColor color : DyeColor.values()) {
			cases.add(ItemModelUtils.when(color, ItemModelUtils.tintedModel(painted, ItemModelUtils.constantTint(-1),
				ItemModelUtils.constantTint(CommonColors.TEXTURE_TINT_COLORS.pick(color)))));
		}
		gen.itemModelOutput.accept(brush, ItemModelUtils.select(new ComponentContents<>(LogisticsContent.PIPE_COLOR),
			ItemModelUtils.plainModel(clean), cases));
	}
}

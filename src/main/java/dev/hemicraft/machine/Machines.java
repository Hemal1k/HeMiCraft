package dev.hemicraft.machine;

import dev.hemicraft.HeMiCraft;
import dev.hemicraft.core.registry.Reg;
import dev.hemicraft.core.registry.Tab;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import org.jspecify.annotations.Nullable;

/** Registration of machine blocks together with their block entity type and menus. */
public final class Machines {
	private Machines() {
	}

	/** Creates a machine block entity for a known type. */
	@FunctionalInterface
	public interface EntityFactory<T extends MachineBlockEntity> {
		T create(BlockEntityType<T> type, BlockPos pos, BlockState state);
	}

	/** One of the {@link MachineBlock} constructors. */
	@FunctionalInterface
	public interface BlockFactory {
		MachineBlock create(Supplier<? extends BlockEntityType<? extends MachineBlockEntity>> type,
			BiFunction<BlockPos, BlockState, ? extends MachineBlockEntity> factory, BlockBehaviour.Properties properties);
	}

	public record Entry<T extends MachineBlockEntity>(MachineBlock block, BlockEntityType<T> type) {
	}

	/** Metal machine casing properties: pickaxe, needs a tool, resists small explosions. */
	public static BlockBehaviour.Properties properties() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0F, 6.0F).requiresCorrectToolForDrops()
			.sound(BlockSoundSets.METAL);
	}

	public static <T extends MachineBlockEntity> Entry<T> register(String name, String names, BlockFactory blockFactory,
			EntityFactory<T> entityFactory, BlockBehaviour.Properties properties, Tab tab,
			@Nullable BiFunction<Block, Item.Properties, Item> itemFactory) {
		Holder<T> holder = new Holder<>();
		BiFunction<BlockPos, BlockState, T> create = (pos, state) -> entityFactory.create(holder.get(), pos, state);
		MachineBlock block = Reg.block(name, p -> blockFactory.create(holder, create, p), properties, names, Reg.BlockModel.CUSTOM, tab,
			itemFactory == null ? BlockItem::new : itemFactory);
		holder.type = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, HeMiCraft.id(name),
			new BlockEntityType<>(create::apply, Set.of(block)));
		MachineBlockEntity.registerEnergy(holder.type);
		return new Entry<>(block, holder.type);
	}

	/** A menu type for one screen layout. */
	public static MenuType<MachineMenu> menu(String name, MachineLayout layout) {
		MenuHolder holder = new MenuHolder();
		holder.type = Registry.register(BuiltInRegistries.MENU, HeMiCraft.id(name),
			new MenuType<>((id, inventory) -> new MachineMenu(holder.type, id, inventory, layout), FeatureFlags.VANILLA_SET));
		MENUS.add(holder.type);
		return holder.type;
	}

	/** Every machine menu type, so the client can give each one the generic machine screen. */
	public static java.util.List<MenuType<MachineMenu>> menus() {
		return java.util.Collections.unmodifiableList(MENUS);
	}

	private static final java.util.List<MenuType<MachineMenu>> MENUS = new java.util.ArrayList<>();

	private static final class Holder<T extends MachineBlockEntity> implements Supplier<BlockEntityType<T>> {
		private BlockEntityType<T> type;

		@Override
		public BlockEntityType<T> get() {
			return type;
		}
	}

	private static final class MenuHolder {
		private MenuType<MachineMenu> type;
	}
}

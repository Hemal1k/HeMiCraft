package dev.hemicraft.logistics.terminal;

import dev.hemicraft.HeMiCraft;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** What an open storage terminal and the server tell each other. */
public final class TerminalPackets {
	private TerminalPackets() {
	}

	/** Server to client: new amounts; 0 when there are none any more. */
	public record Contents(int menu, int stores, Map<ItemVariant, Long> amounts) implements CustomPacketPayload {
		public static final Type<Contents> TYPE = new Type<>(HeMiCraft.id("terminal_contents"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Contents> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Contents::menu,
			ByteBufCodecs.VAR_INT, Contents::stores, ByteBufCodecs.map(HashMap::new, ItemVariant.PACKET_CODEC, ByteBufCodecs.VAR_LONG), Contents::amounts, Contents::new);

		@Override
		public Type<Contents> type() {
			return TYPE;
		}
	}

	/** Server to client: what the crafters of the network can make, and how many crafts are queued. */
	public record Craftable(int menu, int jobs, List<ItemVariant> items) implements CustomPacketPayload {
		public static final Type<Craftable> TYPE = new Type<>(HeMiCraft.id("terminal_craftable"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Craftable> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Craftable::menu,
			ByteBufCodecs.VAR_INT, Craftable::jobs, ItemVariant.PACKET_CODEC.apply(ByteBufCodecs.list(4096)), Craftable::items, Craftable::new);

		@Override
		public Type<Craftable> type() {
			return TYPE;
		}
	}

	public enum Action {
		/** Into the hand. */
		TAKE_STACK, TAKE_HALF,
		/** Into the inventory. */
		MOVE_STACK,
		/** From the hand. */
		PUT_ALL, PUT_ONE,
		CLEAR_GRID,
		/** Have the crafters make one, or a stack (ADR-0069). */
		CRAFT_ONE, CRAFT_STACK;

		private static final Action[] VALUES = values();
	}

	/** Client to server: a click on the stored items. */
	public record Click(int menu, int action, ItemVariant variant) implements CustomPacketPayload {
		public static final Type<Click> TYPE = new Type<>(HeMiCraft.id("terminal_click"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Click> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Click::menu,
			ByteBufCodecs.VAR_INT, Click::action, ItemVariant.PACKET_CODEC, Click::variant, Click::new);

		@Override
		public Type<Click> type() {
			return TYPE;
		}
	}

	/** Client to server: lay these items out in the crafting grid. */
	public record Recipe(int menu, List<ItemVariant> grid) implements CustomPacketPayload {
		public static final Type<Recipe> TYPE = new Type<>(HeMiCraft.id("terminal_recipe"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Recipe> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Recipe::menu,
			ItemVariant.PACKET_CODEC.apply(ByteBufCodecs.list(TerminalMenu.GRID)), Recipe::grid, Recipe::new);

		@Override
		public Type<Recipe> type() {
			return TYPE;
		}
	}

	static void init() {
		PayloadTypeRegistry.clientboundPlay().register(Contents.TYPE, Contents.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Craftable.TYPE, Craftable.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Click.TYPE, Click.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Recipe.TYPE, Recipe.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Click.TYPE, (click, context) -> {
			if (context.player().containerMenu instanceof TerminalMenu menu && menu.containerId == click.menu() && menu.stillValid(context.player())
				&& click.action() >= 0 && click.action() < Action.VALUES.length) {
				menu.act(Action.VALUES[click.action()], click.variant());
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(Recipe.TYPE, (recipe, context) -> {
			if (context.player().containerMenu instanceof TerminalMenu menu && menu.containerId == recipe.menu() && menu.stillValid(context.player())) {
				menu.layOut(recipe.grid());
			}
		});
	}
}

package dev.hemicraft.backpack;

import dev.hemicraft.HeMiCraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: the player pressed the backpack key. */
public record OpenBackpackPayload() implements CustomPacketPayload {
	public static final Type<OpenBackpackPayload> TYPE = new Type<>(HeMiCraft.id("open_backpack"));
	public static final StreamCodec<RegistryFriendlyByteBuf, OpenBackpackPayload> CODEC = StreamCodec.unit(new OpenBackpackPayload());

	@Override
	public Type<OpenBackpackPayload> type() {
		return TYPE;
	}
}

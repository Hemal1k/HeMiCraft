package dev.hemicraft.energy.monitor;

import dev.hemicraft.HeMiCraft;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to client: what an open energy monitor shows.
 *
 * @param seconds see {@link EnergyHistory#values()}
 */
public record EnergyReading(int menu, boolean connected, long stored, long capacity, int[] seconds, int[] minutes) implements CustomPacketPayload {
	public static final Type<EnergyReading> TYPE = new Type<>(HeMiCraft.id("energy_reading"));
	private static final StreamCodec<ByteBuf, int[]> VALUES = new StreamCodec<>() {
		@Override
		public int[] decode(ByteBuf buffer) {
			int length = VarInt.read(buffer);
			if (length < 0 || length > EnergyHistory.LENGTH * EnergyHistory.SERIES) {
				throw new DecoderException("Too many values: " + length);
			}
			int[] values = new int[length];
			for (int i = 0; i < length; i++) {
				values[i] = VarInt.read(buffer);
			}
			return values;
		}

		@Override
		public void encode(ByteBuf buffer, int[] values) {
			VarInt.write(buffer, values.length);
			for (int value : values) {
				VarInt.write(buffer, value);
			}
		}
	};
	public static final StreamCodec<ByteBuf, EnergyReading> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, EnergyReading::menu,
		ByteBufCodecs.BOOL, EnergyReading::connected, ByteBufCodecs.VAR_LONG, EnergyReading::stored, ByteBufCodecs.VAR_LONG, EnergyReading::capacity,
		VALUES, EnergyReading::seconds, VALUES, EnergyReading::minutes, EnergyReading::new);

	@Override
	public Type<EnergyReading> type() {
		return TYPE;
	}
}

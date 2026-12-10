package dev.hemicraft.redstone.tool;

import dev.hemicraft.logistics.pipe.PaintbrushItem;
import dev.hemicraft.energy.cable.ControlNets;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.core.BlockPos;
import java.util.Locale;
import dev.hemicraft.machine.MachineBlockEntity;
import dev.hemicraft.machine.EnergyBuffer;
import dev.hemicraft.energy.net.EnergyNets;
import dev.hemicraft.energy.net.EnergyGrid;
import dev.hemicraft.energy.cable.CableType;
import dev.hemicraft.energy.cable.CableBlock;
import dev.hemicraft.energy.EnergyText;
import dev.hemicraft.redstone.gate.GatePart;
import dev.hemicraft.redstone.part.Part;
import dev.hemicraft.redstone.part.PartHostBlockEntity;
import dev.hemicraft.redstone.wire.WireKind;
import dev.hemicraft.redstone.wire.WirePart;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** Shows the signal of a wire or gate, the energy of a cable or machine and its grid, or the redstone power a block receives. */
public class MultimeterItem extends Item {
	public static final String WIRE = "message.hemicraft.multimeter.wire";
	public static final String BUNDLED = "message.hemicraft.multimeter.bundled";
	public static final String GATE = "message.hemicraft.multimeter.gate";
	public static final String BLOCK = "message.hemicraft.multimeter.block";
	public static final String CABLE = "message.hemicraft.multimeter.cable";
	public static final String MACHINE = "message.hemicraft.multimeter.machine";
	public static final String GRID = "message.hemicraft.multimeter.grid";
	public static final String CORE = "message.hemicraft.multimeter.core";
	public static final String LISTENS = "message.hemicraft.multimeter.listens";

	public MultimeterItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Level level = context.getLevel();
		Player player = context.getPlayer();
		if (player == null) {
			return InteractionResult.PASS;
		}
		if (!level.isClientSide()) {
			player.sendOverlayMessage(read(level, context, player));
		}
		return InteractionResult.SUCCESS;
	}

	private static Component read(Level level, UseOnContext context, Player player) {
		if (level.getBlockEntity(context.getClickedPos()) instanceof PartHostBlockEntity host) {
			int slot = host.pick(player);
			Part part = slot >= 0 ? host.part(slot) : null;
			if (part instanceof WirePart wire) {
				if (wire.kind() == WireKind.BUNDLED) {
					StringBuilder channels = new StringBuilder();
					for (int c = 0; c < WirePart.CHANNELS; c++) {
						channels.append(wire.channel(c) > 0 ? Integer.toHexString(c) : "-");
					}
					return Component.translatable(BUNDLED, channels.toString());
				}
				return Component.translatable(WIRE, wire.strength());
			}
			if (part instanceof GatePart gate) {
				return Component.translatable(GATE, sides(gate, true), sides(gate, false));
			}
		}
		BlockPos pos = context.getClickedPos();
		if (level.getBlockState(pos).getBlock() instanceof CableBlock cable) {
			CableType type = cable.type();
			MutableComponent text = withGrid(level, pos, Component.translatable(CABLE, cable.getName(), EnergyText.number(type.capacity()),
				type.lossMilli() / 1000 + "." + String.format(Locale.ROOT, "%03d", type.lossMilli() % 1000).replaceAll("0+$", "").replaceAll("^$", "0")));
			if (level.getBlockState(pos).getValue(CableBlock.CORE) && level instanceof ServerLevel server) {
				int mask = ControlNets.get(server).channels(pos);
				StringBuilder channels = new StringBuilder();
				for (int c = 0; c < WirePart.CHANNELS; c++) {
					channels.append((mask >> c & 1) != 0 ? Integer.toHexString(c) : "-");
				}
				text.append(Component.translatable(CORE, channels.toString()));
			}
			return text;
		}
		if (level.getBlockEntity(pos) instanceof MachineBlockEntity machine) {
			EnergyBuffer energy = machine.energy();
			return withGrid(level, pos, Component.translatable(MACHINE, EnergyText.number(energy.stored()), EnergyText.number(energy.capacity())))
				.append(Component.translatable(LISTENS, PaintbrushItem.channelText(machine.controlChannel())));
		}
		return Component.translatable(BLOCK, level.getBestNeighborSignal(pos));
	}

	/** Adds what the grid of {@code pos} made and used in the last tick, if it has one. */
	private static MutableComponent withGrid(Level level, BlockPos pos, MutableComponent text) {
		EnergyGrid grid = level instanceof ServerLevel server ? EnergyNets.get(server).grid(pos) : null;
		if (grid == null) {
			return text;
		}
		return text.append(Component.translatable(GRID, EnergyText.rate((int) Math.min(Integer.MAX_VALUE, grid.produced() * 10)),
			EnergyText.rate((int) Math.min(Integer.MAX_VALUE, grid.consumed() * 10))));
	}

	/** Inputs or outputs as "F15 R0 B0 L0". */
	private static String sides(GatePart gate, boolean inputs) {
		String[] names = {"F", "R", "B", "L"};
		StringBuilder text = new StringBuilder();
		for (int side = 0; side < 4; side++) {
			if (!text.isEmpty()) {
				text.append(' ');
			}
			text.append(names[side]).append(inputs ? gate.input(side) : gate.output(side));
		}
		return text.toString();
	}
}

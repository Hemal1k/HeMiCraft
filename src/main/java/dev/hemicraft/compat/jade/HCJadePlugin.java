package dev.hemicraft.compat.jade;

import dev.hemicraft.HeMiCraft;
import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.machine.MachineBlockEntity;
import dev.hemicraft.processing.InductionFurnaceBlockEntity;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import org.jspecify.annotations.Nullable;

/**
 * Jade integration, server side (optional; loaded through the {@code jade} entrypoint only when Jade is installed).
 * Jade already shows stored energy through Team Reborn Energy; this sends the voltage tier and the generation rate
 * or transformer mode (and the induction furnace heat), which the client half ({@code HCJadeClientPlugin}) displays.
 */
@WailaPlugin
public final class HCJadePlugin implements IWailaPlugin {
	public static final Identifier MACHINE = HeMiCraft.id("machine");

	/** Client half, set by the client initializer when Jade is loaded; stays null on dedicated servers. */
	public static @Nullable Consumer<IWailaClientRegistration> clientRegistration;

	@Override
	public void register(IWailaCommonRegistration registration) {
		registration.registerBlockDataProvider(MachineData.INSTANCE, MachineBlockEntity.class);
	}

	@Override
	public void registerClient(IWailaClientRegistration registration) {
		if (clientRegistration != null) {
			clientRegistration.accept(registration);
		}
	}

	private enum MachineData implements IServerDataProvider<BlockAccessor> {
		INSTANCE;

		@Override
		public void appendServerData(CompoundTag data, BlockAccessor accessor) {
			if (accessor.getBlockEntity() instanceof MachineBlockEntity machine) {
				EnergyTier in = machine.energy().inputTier();
				EnergyTier out = machine.energy().outputTier();
				data.putInt("tier", Math.max(in.ordinal(), out.ordinal()));
				data.putInt("info", machine.layout().info().ordinal());
				data.putInt("rate", machine.rate());
				data.putBoolean("overvoltage", machine.overvoltage());
				if (machine instanceof InductionFurnaceBlockEntity furnace) {
					data.putInt("heat", furnace.heat());
				}
				if (machine instanceof dev.hemicraft.logistics.engine.EngineBlockEntity engine) {
					data.putInt("engine_heat", (int) engine.heat());
				}
			}
		}

		@Override
		public Identifier getUid() {
			return MACHINE;
		}
	}
}

package dev.hemicraft.mixin;

import java.util.Set;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Registers the job site of the engineer together with its block states. */
@Mixin(PoiTypes.class)
public interface PoiTypesInvoker {
	@Invoker("register")
	static PoiType hemicraft$register(Registry<PoiType> registry, ResourceKey<PoiType> id, Set<BlockState> states, int maxTickets, int validRange) {
		throw new AssertionError();
	}
}

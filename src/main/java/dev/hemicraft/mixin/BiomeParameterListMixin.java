package dev.hemicraft.mixin;

import com.mojang.datafixers.util.Pair;
import dev.hemicraft.core.config.CommonConfig;
import dev.hemicraft.worldgen.HCFeatures;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Turns the driest part of the savannas into oil barrens, on the side of the weirdness noise where vanilla has no variant. */
@Mixin(MultiNoiseBiomeSourceParameterList.class)
public abstract class BiomeParameterListMixin {
	@Shadow
	@Final
	@Mutable
	private Climate.ParameterList<Holder<Biome>> parameters;

	@Inject(method = "<init>", at = @At("TAIL"))
	private void hemicraft$addBarrens(MultiNoiseBiomeSourceParameterList.Preset preset, HolderGetter<Biome> biomes, CallbackInfo info) {
		// the vanilla registries that datagen builds do not know our biome
		if (preset != MultiNoiseBiomeSourceParameterList.Preset.OVERWORLD || !CommonConfig.get().worldgen.oilBarrens
				|| System.getProperty("fabric-api.datagen") != null) {
			return;
		}
		long dry = Climate.quantizeCoord(-0.35F);
		List<Pair<Climate.ParameterPoint, Holder<Biome>>> list = new ArrayList<>();
		for (Pair<Climate.ParameterPoint, Holder<Biome>> entry : parameters.values()) {
			boolean savanna = entry.getSecond().is(Biomes.SAVANNA) || entry.getSecond().is(Biomes.SAVANNA_PLATEAU);
			boolean barrens = savanna && entry.getFirst().humidity().max() <= dry && entry.getFirst().weirdness().min() > 0;
			list.add(barrens ? Pair.of(entry.getFirst(), biomes.getOrThrow(HCFeatures.OIL_BARRENS)) : entry);
		}
		parameters = new Climate.ParameterList<>(list);
	}
}

package dev.hemicraft.mixin.client;

import dev.hemicraft.client.texture.TextureRegenerator;
import java.util.List;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ReloadableResourceManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Adds the textures repainted from the active resource packs to every client resource reload (ADR-0027). */
@Mixin(ReloadableResourceManager.class)
abstract class ReloadableResourceManagerMixin {
	@Shadow
	@Final
	private PackType type;

	@ModifyVariable(method = "createReload", at = @At("HEAD"), argsOnly = true)
	private List<PackResources> hemicraft$repaintTextures(List<PackResources> packs) {
		return type == PackType.CLIENT_RESOURCES ? TextureRegenerator.inject(packs) : packs;
	}
}

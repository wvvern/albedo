package dev.albedo.legacy.mixin;

import dev.albedo.legacy.LegacyHooks;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * The atlas texture of the particles that draw bits of items and blocks (snowball hits, crumbs, block breaking); optional,
 * because a mod can draw the particles in its own way.
 */
@Mixin(ParticleManager.class)
public abstract class ParticleBitsMixin {
    @ModifyArg(method = "renderParticles", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/texture/TextureManager;bindTexture(Lnet/minecraft/util/ResourceLocation;)V"))
    private ResourceLocation albedo$bits(ResourceLocation texture) {
        return LegacyHooks.particleTexture(texture);
    }
}

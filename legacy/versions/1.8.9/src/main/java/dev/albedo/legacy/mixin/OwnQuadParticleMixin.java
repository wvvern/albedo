package dev.albedo.legacy.mixin;

import dev.albedo.legacy.TintedParticle;
import net.minecraft.client.particle.EntityBreakingFX;
import net.minecraft.client.particle.EntityDiggingFX;
import net.minecraft.client.particle.EntityFirework;
import net.minecraft.client.particle.EntityLargeExplodeFX;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({EntityBreakingFX.class, EntityDiggingFX.class, EntityLargeExplodeFX.class, EntityFirework.OverlayFX.class})
public abstract class OwnQuadParticleMixin {
    @Inject(method = "renderParticle", at = @At("HEAD"), require = 0)
    private void albedo$tint(CallbackInfo ci) {
        ((TintedParticle) this).albedoDraws();
    }
}

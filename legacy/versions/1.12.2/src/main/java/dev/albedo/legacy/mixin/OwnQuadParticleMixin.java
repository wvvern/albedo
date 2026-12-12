package dev.albedo.legacy.mixin;

import dev.albedo.legacy.TintedParticle;
import net.minecraft.client.particle.ParticleBreaking;
import net.minecraft.client.particle.ParticleDigging;
import net.minecraft.client.particle.ParticleExplosionLarge;
import net.minecraft.client.particle.ParticleFirework;
import net.minecraft.client.particle.ParticleSweepAttack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The particles that draw their quad with a color but without the method of their parent class, for {@link ParticleTintMixin}. */
@Mixin({ParticleBreaking.class, ParticleDigging.class, ParticleExplosionLarge.class, ParticleSweepAttack.class, ParticleFirework.Overlay.class})
public abstract class OwnQuadParticleMixin {
    @Inject(method = "renderParticle", at = @At("HEAD"), require = 0)
    private void albedo$tint(CallbackInfo ci) {
        ((TintedParticle) this).albedoDraws();
    }
}

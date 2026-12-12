package dev.albedo.legacy.mixin;

import dev.albedo.legacy.LegacyHooks;
import dev.albedo.legacy.TintedParticle;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The color that a particle multiplies its texture with, before it draws. */
@Mixin(Particle.class)
public abstract class ParticleTintMixin implements TintedParticle {
    @Shadow
    protected float particleRed;
    @Shadow
    protected float particleGreen;
    @Shadow
    protected float particleBlue;
    @Shadow
    protected int particleTextureIndexX;
    @Shadow
    protected int particleTextureIndexY;
    @Shadow
    protected TextureAtlasSprite particleTexture;

    @Inject(method = "renderParticle", at = @At("HEAD"), require = 0)
    private void albedo$tint(CallbackInfo ci) {
        albedoDraws();
    }

    @Override
    public void albedoDraws() {
        LegacyHooks.particleTint(this, particleTexture, particleTextureIndexX, particleTextureIndexY, particleRed, particleGreen, particleBlue);
    }

    @Override
    public void albedoColor(float r, float g, float b) {
        particleRed = r;
        particleGreen = g;
        particleBlue = b;
    }
}

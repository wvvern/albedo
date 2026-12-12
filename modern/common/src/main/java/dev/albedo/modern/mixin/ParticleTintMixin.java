package dev.albedo.modern.mixin;

import dev.albedo.core.texture.ParticleTints;
import dev.albedo.modern.ModernHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The color that a particle multiplies its texture with, before it draws. The priority puts the hook before the one of
 * Sodium, which draws the quad in its own way at the same place and cancels the rest of the method; so nothing here can
 * give the color back at the end of the method, and {@link ParticleTints} does it later.
 */
//? if >=1.21.9 {
@Mixin(value = net.minecraft.client.particle.SingleQuadParticle.class, priority = 900)
public abstract class ParticleTintMixin implements ParticleTints.Particle {
    @org.spongepowered.asm.mixin.Shadow
    protected float rCol;
    @org.spongepowered.asm.mixin.Shadow
    protected float gCol;
    @org.spongepowered.asm.mixin.Shadow
    protected float bCol;
    @org.spongepowered.asm.mixin.Shadow
    protected net.minecraft.client.renderer.texture.TextureAtlasSprite sprite;

    @Inject(method = "extract", at = @At("HEAD"), require = 0)
    private void albedo$tint(CallbackInfo ci) {
        ModernHooks.particleTint(this, sprite, rCol, gCol, bCol);
    }
//?} else {
/*@Mixin(value = net.minecraft.client.particle.SingleQuadParticle.class, priority = 900)
public abstract class ParticleTintMixin extends net.minecraft.client.particle.Particle implements ParticleTints.Particle {
    private ParticleTintMixin(net.minecraft.client.multiplayer.ClientLevel level, double x, double y, double z) {
        super(level, x, y, z);
    }

    @Inject(method = "render", at = @At("HEAD"), require = 0)
    private void albedo$tint(CallbackInfo ci) {
        if (this instanceof ParticleSpriteAccessor) {
            ModernHooks.particleTint(this, ((ParticleSpriteAccessor) this).albedo$sprite(), rCol, gCol, bCol);
        }
    }
*///?}

    @Override
    public void albedoColor(float r, float g, float b) {
        rCol = r;
        gCol = g;
        bCol = b;
    }
}

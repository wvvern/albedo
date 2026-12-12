package dev.albedo.modern.mixin;

import dev.albedo.modern.ModernHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The atlas texture of the particles that draw bits of items and blocks (snowball hits, crumbs, block breaking), where the
 * game asks for it, so that no particle class needs a hook; optional, because a mod can draw the particles in its own way.
 */
//? if >=1.21.9 {
@Mixin(net.minecraft.client.particle.SingleQuadParticle.Layer.class)
public abstract class ParticleBitsMixin {
    //? if >=1.21.11 {
    @org.spongepowered.asm.mixin.injection.Inject(method = "textureAtlasLocation", at = @At("RETURN"), cancellable = true, require = 0)
    private void albedo$bits(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<net.minecraft.resources.Identifier> cir) {
        cir.setReturnValue(ModernHooks.particleTexture(cir.getReturnValue()));
    }
    //?} else {
    /*@org.spongepowered.asm.mixin.injection.Inject(method = "textureAtlasLocation", at = @At("RETURN"), cancellable = true, require = 0)
    private void albedo$bits(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<net.minecraft.resources.ResourceLocation> cir) {
        cir.setReturnValue(ModernHooks.particleTexture(cir.getReturnValue()));
    }
    *///?}
}
//?} elif >=1.21.4 {
/*@Mixin(net.minecraft.client.particle.ParticleRenderType.class)
public abstract class ParticleBitsMixin {
    @org.spongepowered.asm.mixin.injection.Inject(method = "renderType", at = @At("RETURN"), cancellable = true, require = 0)
    private void albedo$bits(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<net.minecraft.client.renderer.RenderType> cir) {
        if ((Object) this != net.minecraft.client.particle.ParticleRenderType.TERRAIN_SHEET) return;
        net.minecraft.resources.ResourceLocation atlas = net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS;
        net.minecraft.resources.ResourceLocation texture = ModernHooks.particleTexture(atlas);
        if (texture != atlas) cir.setReturnValue(net.minecraft.client.renderer.RenderType.translucentParticle(texture));
    }
}
*///?} else {
/*// The first anonymous class is TERRAIN_SHEET on each of these versions.
@Mixin(targets = "net.minecraft.client.particle.ParticleRenderType$1")
public abstract class ParticleBitsMixin {
    //? if >=1.17 {
    @org.spongepowered.asm.mixin.injection.ModifyArg(method = "begin", require = 0, index = 1, at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/systems/RenderSystem;setShaderTexture(ILnet/minecraft/resources/ResourceLocation;)V"))
    //?} else {
    /^@org.spongepowered.asm.mixin.injection.ModifyArg(method = "begin", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/texture/TextureManager;bind(Lnet/minecraft/resources/ResourceLocation;)V"))
    ^///?}
    private net.minecraft.resources.ResourceLocation albedo$bits(net.minecraft.resources.ResourceLocation atlas) {
        return ModernHooks.particleTexture(atlas);
    }
}
*///?}

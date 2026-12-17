package dev.albedo.modern.mixin;

import dev.albedo.modern.ModernHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//? if >=26.1 {
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
//?} else {
/*import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
*///?}

/**
 * Always bright: each light level is white. A high brightness setting is not enough: torch light has a color and flickers, and
 * the game does not raise the weaker channels of a color whose strongest channel is full. The only profiler pop of the method
 * comes after the game made the light levels, once a tick.
 */
//? if >=26.1 {
@Mixin(LightmapRenderStateExtractor.class)
//?} else {
/*@Mixin(net.minecraft.client.renderer.LightTexture.class)
*///?}
public abstract class FullbrightMixin {
    //? if >=26.1 {
    @Inject(method = "extract", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/profiling/ProfilerFiller;pop()V"))
    private void albedo$white(LightmapRenderState state, float partialTick, CallbackInfo ci) {
        if (!ModernHooks.alwaysBright()) return;
        state.ambientColor = LightmapRenderStateExtractor.WHITE;
        state.skyFactor = state.blockFactor = state.nightVisionEffectIntensity = 0;
        state.brightness = state.darknessEffectScale = state.bossOverlayWorldDarkening = 0;
    }
    //?} elif gpu_device {
    /*@Shadow @Final private com.mojang.blaze3d.textures.GpuTexture texture;

    @Inject(method = "updateLightTexture", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/profiling/ProfilerFiller;pop()V"))
    private void albedo$white(float partialTick, CallbackInfo ci) {
        if (!ModernHooks.alwaysBright()) return;
        com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder().clearColorTexture(texture, 0xFFFFFFFF);
    }
    *///?} elif frame_graph {
    /*@Shadow @Final private com.mojang.blaze3d.pipeline.TextureTarget target;

    @Inject(method = "updateLightTexture", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/profiling/ProfilerFiller;pop()V"))
    private void albedo$white(float partialTick, CallbackInfo ci) {
        if (!ModernHooks.alwaysBright()) return;
        target.setClearColor(1, 1, 1, 1);
        target.clear();
    }
    *///?} else {
    /*@Shadow @Final private com.mojang.blaze3d.platform.NativeImage lightPixels;

    @Inject(method = "updateLightTexture",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/texture/DynamicTexture;upload()V"))
    private void albedo$white(float partialTick, CallbackInfo ci) {
        if (ModernHooks.alwaysBright()) lightPixels.fillRect(0, 0, lightPixels.getWidth(), lightPixels.getHeight(), 0xFFFFFFFF);
    }
    *///?}
}

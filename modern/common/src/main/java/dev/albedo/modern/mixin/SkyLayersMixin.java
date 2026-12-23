package dev.albedo.modern.mixin;

import dev.albedo.modern.ModernSky;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//? if >=26.3 {
@Mixin(net.minecraft.client.renderer.SkyRenderer.class)
public abstract class SkyLayersMixin {
    //? if >=26.4 {
    @Inject(method = "prepare", at = @At("HEAD"))
    private void albedo$upload(net.minecraft.client.renderer.state.level.SkyRenderState state, CallbackInfo ci) {
        boolean colorOnly = net.minecraft.client.Minecraft.getInstance().options.improvedFog().get();
        dev.albedo.modern.PearlSky.beforePass(state.skybox == net.minecraft.world.level.dimension.DimensionType.Skybox.OVERWORLD, colorOnly);
    }
    //?} else {
    /*@Inject(method = "render", at = @At("HEAD"))
    private void albedo$upload(com.mojang.renderpearl.api.buffers.GpuBufferSlice fog,
                               net.minecraft.client.renderer.state.level.SkyRenderState state, CallbackInfo ci) {
        dev.albedo.modern.PearlSky.beforePass(state.skybox == net.minecraft.world.level.dimension.DimensionType.Skybox.OVERWORLD);
    }
    *///?}

    @Inject(method = "renderSkyDisc", at = @At("HEAD"), cancellable = true)
    private void albedo$sky(com.mojang.renderpearl.api.commands.RenderPass pass, org.joml.Vector3fc color, CallbackInfo ci) {
        if (dev.albedo.modern.PearlSky.draw(pass)) ci.cancel();
    }

    //? if >=26.4 {
    @Inject(method = "renderSkyOccluder", at = @At("HEAD"), cancellable = true)
    private void albedo$darkDisc(com.mojang.renderpearl.api.commands.RenderPass pass, org.joml.Vector4f fogColor, CallbackInfo ci) {
        if (ModernSky.replacedDisc()) ci.cancel();
    }
    //?} else {
    /*@Inject(method = "renderDarkDisc", at = @At("HEAD"), cancellable = true)
    private void albedo$darkDisc(com.mojang.renderpearl.api.commands.RenderPass pass, CallbackInfo ci) {
        if (ModernSky.replacedDisc()) ci.cancel();
    }
    *///?}

    @Inject(method = "renderSunriseAndSunset", at = @At("HEAD"), cancellable = true)
    private void albedo$sunrise(com.mojang.renderpearl.api.commands.RenderPass pass, com.mojang.blaze3d.vertex.PoseStack pose, float angle,
                                org.joml.Vector4fc color, CallbackInfo ci) {
        if (ModernSky.replacedDisc()) ci.cancel();
    }

    @Inject(method = "renderStars", at = @At("HEAD"), cancellable = true)
    private void albedo$stars(com.mojang.renderpearl.api.commands.RenderPass pass, float brightness, com.mojang.blaze3d.vertex.PoseStack pose,
                              CallbackInfo ci) {
        if (ModernSky.hidesStarsThisPass()) ci.cancel();
    }
}
//?} elif >=1.21.6 {
/*@Mixin(net.minecraft.client.renderer.SkyRenderer.class)
public abstract class SkyLayersMixin {
    // The parameters of these methods change between the versions, so the handlers take none of them.
    @Inject(method = "renderSkyDisc", at = @At("HEAD"), cancellable = true)
    private void albedo$sky(CallbackInfo ci) {
        if (dev.albedo.modern.PrecompiledSky.draw()) ci.cancel();
    }

    @Inject(method = "renderDarkDisc", at = @At("HEAD"), cancellable = true)
    private void albedo$darkDisc(CallbackInfo ci) {
        if (ModernSky.replacedDisc()) ci.cancel();
    }

    @Inject(method = "renderSunriseAndSunset", at = @At("HEAD"), cancellable = true)
    private void albedo$sunrise(CallbackInfo ci) {
        if (ModernSky.replacedDisc()) ci.cancel();
    }

    @Inject(method = "renderStars", at = @At("HEAD"), cancellable = true)
    private void albedo$stars(CallbackInfo ci) {
        if (ModernSky.hidesStarsThisPass()) ci.cancel();
    }
}
*///?}

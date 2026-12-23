package dev.albedo.modern.mixin;

//? if >=26.3 {
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
//?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//? if >=26.4 {
@Mixin(net.minecraft.client.renderer.LevelRenderer.class)
public abstract class SkyAfterSolidMixin {
    @org.spongepowered.asm.mixin.Shadow @org.spongepowered.asm.mixin.Final
    private net.minecraft.client.renderer.LevelTargetBundle targets;

    @Inject(method = "executeSolid", at = @At("TAIL"), require = 0)
    private void albedo$skyAfterSolid(net.minecraft.client.renderer.chunk.ChunkSectionsToRender sections,
                                      net.minecraft.client.renderer.chunk.ChunkSectionsToRender.ImprovedFogTextures fogTextures,
                                      net.minecraft.client.renderer.feature.FeatureRenderDispatcher.PreparedFrame frame,
                                      com.mojang.renderpearl.api.commands.RenderPass pass, boolean hasWaterMask, CallbackInfo ci) {
        dev.albedo.modern.PearlSky.afterSolid(pass);
    }

    // The solid world and the classic transparency share one pass, and no pass can open inside it.
    @Inject(method = "lambda$addMainPass$0", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;executeSolid"
            + "(Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender;"
            + "Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender$ImprovedFogTextures;"
            + "Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;"
            + "Lcom/mojang/renderpearl/api/commands/RenderPass;Z)V", shift = At.Shift.AFTER), require = 0)
    private void albedo$splitMainPass(CallbackInfo ci, @Local com.mojang.blaze3d.pipeline.RenderTarget main,
                                      @Local com.mojang.renderpearl.api.textures.GpuSampler nearest,
                                      @Local LocalRef<com.mojang.renderpearl.api.commands.RenderPass> pass) {
        com.mojang.blaze3d.pipeline.RenderTarget waterMask = targets.waterMask != null ? targets.waterMask.get() : null;
        pass.set(dev.albedo.modern.PearlSky.splitPass(pass.get(), main, waterMask, nearest));
    }

    @Inject(method = "blitSky", at = @At("HEAD"), cancellable = true, require = 0)
    private void albedo$skipBlitSky(com.mojang.renderpearl.api.commands.RenderPass pass, com.mojang.renderpearl.api.textures.GpuSampler sampler,
                                    CallbackInfo ci) {
        if (dev.albedo.modern.PearlSky.cancelsBlitSky()) ci.cancel();
    }
}
//?} elif >=26.3 {
/*@Mixin(net.minecraft.client.renderer.LevelRenderer.class)
public abstract class SkyAfterSolidMixin {
    @Inject(method = "executeSolid", at = @At("TAIL"), require = 0)
    private void albedo$skyAfterSolid(net.minecraft.client.renderer.chunk.ChunkSectionsToRender sections,
                                      net.minecraft.client.renderer.feature.FeatureRenderDispatcher.PreparedFrame frame,
                                      com.mojang.renderpearl.api.commands.RenderPass pass, CallbackInfo ci) {
        dev.albedo.modern.PearlSky.afterSolid(pass);
    }

    // The solid world and the classic transparency share one pass, and no pass can open inside it.
    @Inject(method = "lambda$addMainPass$0", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;executeSolid"
            + "(Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender;"
            + "Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;"
            + "Lcom/mojang/renderpearl/api/commands/RenderPass;)V", shift = At.Shift.AFTER), require = 0)
    private void albedo$splitMainPass(CallbackInfo ci, @Local com.mojang.blaze3d.pipeline.RenderTarget main,
                                      @Local LocalRef<com.mojang.renderpearl.api.commands.RenderPass> pass) {
        pass.set(dev.albedo.modern.PearlSky.splitPass(pass.get(), main));
    }
}
*///?} elif >=1.21.6 {
/*@Mixin(com.mojang.blaze3d.platform.Lighting.class)
public abstract class SkyAfterSolidMixin {
    // The level renderer sets the light of the level directly after the solid terrain, also when Sodium draws the terrain.
    @Inject(method = "setupFor", at = @At("HEAD"), require = 0)
    private void albedo$skyAfterSolid(com.mojang.blaze3d.platform.Lighting.Entry entry, CallbackInfo ci) {
        if (entry == com.mojang.blaze3d.platform.Lighting.Entry.LEVEL) dev.albedo.modern.PrecompiledSky.afterSolid();
    }
}
*///?} elif >=1.20.5 {
/*@Mixin(net.minecraft.client.renderer.LevelRenderer.class)
public abstract class SkyAfterSolidMixin {
    @Inject(method = "renderSectionLayer", at = @At("TAIL"), require = 0)
    private void albedo$skyAfterSolid(net.minecraft.client.renderer.RenderType type, double x, double y, double z,
                                      org.joml.Matrix4f modelView, org.joml.Matrix4f projection, CallbackInfo ci) {
        dev.albedo.modern.GlSky.afterLayer(type);
    }
}
*///?}

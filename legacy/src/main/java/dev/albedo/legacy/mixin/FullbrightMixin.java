package dev.albedo.legacy.mixin;

import dev.albedo.legacy.LegacyHooks;
import net.minecraft.client.renderer.EntityRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Always bright: each light level is white, so that the flicker and the color of torches do not show. */
@Mixin(EntityRenderer.class)
public abstract class FullbrightMixin {
    @Shadow @Final private int[] lightmapColors;

    @Inject(method = "updateLightmap", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/texture/DynamicTexture;updateDynamicTexture()V"))
    private void albedo$white(CallbackInfo ci) {
        LegacyHooks.light(lightmapColors);
    }
}

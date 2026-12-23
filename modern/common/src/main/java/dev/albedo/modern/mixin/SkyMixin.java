package dev.albedo.modern.mixin;

import dev.albedo.modern.ModernHooks;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
//? if <26.4
/*import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;*/

@Mixin(LevelRenderer.class)
public abstract class SkyMixin {
    //? if >=26.4 {
    @Inject(method = "shouldRenderSky", at = @At("HEAD"), cancellable = true)
    private void albedo$flatSky(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
        if (ModernHooks.overridesSky()) cir.setReturnValue(false);
    }
    //?} else {
    /*// NeoForge 1.21.11 adds an addSkyPass with a fourth parameter and calls only that one, so the hook goes into each overload.
    //? if >=1.21.2 {
    @Inject(method = "addSkyPass*", at = @At("HEAD"), cancellable = true)
    //?} else {
    /^@Inject(method = "renderSky", at = @At("HEAD"), cancellable = true)
    ^///?}
    private void albedo$flatSky(CallbackInfo ci) {
        if (ModernHooks.overridesSky()) ci.cancel();
    }
    *///?}
}

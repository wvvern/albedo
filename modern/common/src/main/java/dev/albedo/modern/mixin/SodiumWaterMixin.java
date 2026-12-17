package dev.albedo.modern.mixin;

import dev.albedo.modern.ModernHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "me.jellysquid.mods.sodium.client.model.color.DefaultColorProviders$WaterColorProvider", remap = false)
public abstract class SodiumWaterMixin {
    @Inject(method = "getColor", require = 0, at = @At("HEAD"), cancellable = true)
    private void albedo$water(CallbackInfoReturnable<Integer> cir) {
        if (ModernHooks.removeSodiumWaterTint()) cir.setReturnValue(0xFFFFFFFF);
    }
}

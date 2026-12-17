package dev.albedo.modern.mixin;

import dev.albedo.modern.ModernHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.minecraft.world.level.DryFoliageColor")
public abstract class DryFoliageColorMixin {
    @Inject(method = "init", at = @At("HEAD"), require = 0)
    private static void albedo$flatten(int[] pixels, CallbackInfo ci) {
        ModernHooks.dryFoliageColormap(pixels);
    }
}

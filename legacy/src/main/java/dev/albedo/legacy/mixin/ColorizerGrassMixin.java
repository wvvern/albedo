package dev.albedo.legacy.mixin;

import dev.albedo.legacy.LegacyHooks;
import net.minecraft.world.ColorizerGrass;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ColorizerGrass.class)
public abstract class ColorizerGrassMixin {
    @Inject(method = "setGrassBiomeColorizer", at = @At("HEAD"))
    private static void albedo$flatten(int[] pixels, CallbackInfo ci) {
        LegacyHooks.colormap("grass", pixels);
    }
}

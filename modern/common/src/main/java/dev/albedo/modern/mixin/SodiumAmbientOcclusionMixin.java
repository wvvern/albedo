package dev.albedo.modern.mixin;

//? if >=26.1 {
import dev.albedo.modern.ModernHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.world.LevelSlice", remap = false)
public abstract class SodiumAmbientOcclusionMixin {
    @Inject(method = "useAmbientOcclusion()Z", require = 0, at = @At("HEAD"), cancellable = true)
    private void albedo$ambientOcclusion(CallbackInfoReturnable<Boolean> cir) {
        if (!ModernHooks.sodiumShading()) cir.setReturnValue(false);
    }
}
//?}

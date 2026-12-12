package dev.albedo.modern.mixin;

import dev.albedo.core.config.Toggle;
import dev.albedo.modern.ModernHooks;
import net.minecraft.client.gui.components.BossHealthOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Boss bars off: only the drawing stops, so the fog, music and dark sky of a boss stay. */
@Mixin(value = BossHealthOverlay.class, priority = 500) // as HudMixin
public abstract class BossBarMixin {
    //? if >=26.1 {
    @Inject(method = "extractRenderState", require = 0, at = @At("HEAD"), cancellable = true)
    //?} else {
    /*@Inject(method = "render", require = 0, at = @At("HEAD"), cancellable = true)
    *///?}
    private void albedo$bossBars(CallbackInfo ci) {
        if (ModernHooks.hides(Toggle.BOSS_BARS)) ci.cancel();
    }
}

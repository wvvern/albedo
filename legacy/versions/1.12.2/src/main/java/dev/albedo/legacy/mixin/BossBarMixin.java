package dev.albedo.legacy.mixin;

import dev.albedo.core.config.Toggle;
import dev.albedo.legacy.LegacyHooks;
import net.minecraft.client.gui.GuiBossOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Boss bars off: only the drawing stops, so the fog, music and dark sky of a boss stay. */
@Mixin(value = GuiBossOverlay.class, priority = 500) // as HudMixin
public abstract class BossBarMixin {
    @Inject(method = "renderBossHealth", at = @At("HEAD"), cancellable = true)
    private void albedo$bossBars(CallbackInfo ci) {
        if (LegacyHooks.hides(Toggle.BOSS_BARS)) ci.cancel();
    }
}

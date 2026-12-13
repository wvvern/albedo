package dev.albedo.legacy.mixin;

import dev.albedo.legacy.LegacyHooks;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Client tick without the event bus: drives toggle keys and config-file watching. Also the end of the game. */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = "runTick", at = @At("TAIL"))
    private void albedo$tick(CallbackInfo ci) {
        LegacyHooks.clientTick();
    }

    @Inject(method = "shutdownMinecraftApplet", at = @At("HEAD"))
    private void albedo$shutdown(CallbackInfo ci) {
        LegacyHooks.shutdown();
    }
}

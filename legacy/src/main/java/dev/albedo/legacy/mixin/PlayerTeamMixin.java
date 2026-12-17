package dev.albedo.legacy.mixin;

import dev.albedo.legacy.LegacyTeams;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.RenderPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = RenderPlayer.class, priority = 2000)
public abstract class PlayerTeamMixin {
    // Explicit descriptor skips synthetic bridge methods.
    private static final String DO_RENDER = "doRender(Lnet/minecraft/client/entity/AbstractClientPlayer;DDDFF)V";

    @Inject(method = DO_RENDER, at = @At("HEAD"))
    private void albedo$begin(AbstractClientPlayer player, double x, double y, double z, float yaw, float partialTicks, CallbackInfo ci) {
        LegacyTeams.begin(player);
    }

    @Inject(method = DO_RENDER, at = @At("RETURN"))
    private void albedo$end(AbstractClientPlayer player, double x, double y, double z, float yaw, float partialTicks, CallbackInfo ci) {
        LegacyTeams.end();
    }

    @Inject(method = {"renderRightArm", "renderLeftArm"}, at = @At("HEAD"))
    private void albedo$beginArm(AbstractClientPlayer player, CallbackInfo ci) {
        LegacyTeams.beginArm(player);
    }

    @Inject(method = {"renderRightArm", "renderLeftArm"}, at = @At("RETURN"))
    private void albedo$endArm(AbstractClientPlayer player, CallbackInfo ci) {
        LegacyTeams.end();
    }
}

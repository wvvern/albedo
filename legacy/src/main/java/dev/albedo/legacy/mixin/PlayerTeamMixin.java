package dev.albedo.legacy.mixin;

import dev.albedo.legacy.LegacyTeams;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.RenderPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The player that the game draws, in the world, on a screen or as the first-person arm, for its team look.
 * The high priority puts the start after the hooks of other mods, so that one which cancels the draw leaves no player set.
 */
@Mixin(value = RenderPlayer.class, priority = 2000)
public abstract class PlayerTeamMixin {
    // The descriptor skips the two bridge methods.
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

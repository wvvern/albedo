package dev.albedo.modern.mixin;

import dev.albedo.core.config.Toggle;
import dev.albedo.modern.ModernHooks;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Player name tags off: players show no name, and the game draws the score only with the name. Mobs, armor stands and mannequins
 * keep theirs. The hook is where the game decides and not where it draws, because Entity Culling draws the names of hidden
 * players with another renderer.
 */
@Mixin(value = LivingEntityRenderer.class, priority = 500) // before other mods that answer for players
public abstract class NameTagMixin {
    // Each selector names the descriptor so that it skips the bridge method.
    //? if >=1.21.2 {
    @Inject(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;D)Z", require = 0, at = @At("HEAD"), cancellable = true)
    private void albedo$nameTag(LivingEntity entity, double distanceSq, CallbackInfoReturnable<Boolean> cir) {
        if (ModernHooks.hides(Toggle.NAME_TAGS) && entity instanceof Player) cir.setReturnValue(false);
    }
    //?} else {
    /*@Inject(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;)Z", require = 0, at = @At("HEAD"), cancellable = true)
    private void albedo$nameTag(LivingEntity entity, CallbackInfoReturnable<Boolean> cir) {
        if (ModernHooks.hides(Toggle.NAME_TAGS) && entity instanceof Player) cir.setReturnValue(false);
    }
    *///?}
}

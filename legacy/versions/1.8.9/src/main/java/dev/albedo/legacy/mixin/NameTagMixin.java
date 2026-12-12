package dev.albedo.legacy.mixin;

import dev.albedo.core.config.Toggle;
import dev.albedo.legacy.LegacyHooks;
import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Player name tags off: players show no name, and the game draws the score only with the name. Mobs and armor stands keep theirs. */
@Mixin(value = RendererLivingEntity.class, priority = 500) // before other mods that answer for players
public abstract class NameTagMixin {
    // The descriptor skips the bridge method that takes an Entity.
    @Inject(method = "canRenderName(Lnet/minecraft/entity/EntityLivingBase;)Z", at = @At("HEAD"), cancellable = true)
    private void albedo$nameTag(EntityLivingBase entity, CallbackInfoReturnable<Boolean> cir) {
        if (LegacyHooks.hides(Toggle.NAME_TAGS) && entity instanceof EntityPlayer) cir.setReturnValue(false);
    }
}

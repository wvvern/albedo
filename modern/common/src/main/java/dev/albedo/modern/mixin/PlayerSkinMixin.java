package dev.albedo.modern.mixin;

import dev.albedo.modern.ModernHooks;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The skin, cape and downloaded elytra of a player with a team look: every renderer of the game reads them here, while heads
 * and the player list read the profile, so those keep the normal look.
 */
@Mixin(AbstractClientPlayer.class)
public abstract class PlayerSkinMixin {
    //? if >=1.21.9 {
    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true, require = 0)
    private void albedo$skin(CallbackInfoReturnable<net.minecraft.world.entity.player.PlayerSkin> cir) {
        cir.setReturnValue(ModernHooks.teamSkin((AbstractClientPlayer) (Object) this, cir.getReturnValue()));
    }
    //?} elif >=1.20.2 {
    /*@Inject(method = "getSkin", at = @At("RETURN"), cancellable = true, require = 0)
    private void albedo$skin(CallbackInfoReturnable<net.minecraft.client.resources.PlayerSkin> cir) {
        cir.setReturnValue(ModernHooks.teamSkin((AbstractClientPlayer) (Object) this, cir.getReturnValue()));
    }
    *///?} else {
    /*@Inject(method = {"getSkinTextureLocation", "getCloakTextureLocation", "getElytraTextureLocation"}, at = @At("RETURN"), cancellable = true,
            require = 0)
    private void albedo$skin(CallbackInfoReturnable<net.minecraft.resources.ResourceLocation> cir) {
        cir.setReturnValue(ModernHooks.teamSkin((AbstractClientPlayer) (Object) this, cir.getReturnValue()));
    }
    *///?}
}

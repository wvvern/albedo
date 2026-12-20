package dev.albedo.modern.mixin;

import dev.albedo.modern.ModernHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

//? if >=26.1 {
@Mixin(net.minecraft.world.level.CardinalLighting.class)
//?} else {
/*@Mixin(net.minecraft.client.multiplayer.ClientLevel.class)
*///?}
public abstract class FaceShadeMixin {
    //? if >=26.1 {
    @Inject(method = {"byFace", "down", "up", "north", "south", "west", "east"}, at = @At("HEAD"), cancellable = true)
    //?} else {
    /*@Inject(method = "getShade", at = @At("HEAD"), cancellable = true)
    *///?}
    private void albedo$flat(CallbackInfoReturnable<Float> cir) {
        if (!ModernHooks.shading()) cir.setReturnValue(1.0f);
    }
}

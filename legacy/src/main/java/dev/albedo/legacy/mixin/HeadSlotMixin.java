package dev.albedo.legacy.mixin;

import dev.albedo.legacy.LegacyHooks;
import net.minecraft.client.renderer.entity.layers.LayerCustomHead;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Player armor off: the layer of blocks, skulls and other items in the head slot skips players, not mobs or armor stands. */
@Mixin(value = LayerCustomHead.class, priority = 900)
public abstract class HeadSlotMixin {
    @Inject(method = "doRenderLayer", at = @At("HEAD"), cancellable = true)
    private void albedo$headSlot(EntityLivingBase entity, float limbSwing, float limbSwingAmount, float partialTicks, float age, float yaw,
            float pitch, float scale, CallbackInfo ci) {
        if (LegacyHooks.hideHeadSlot(entity instanceof EntityPlayer)) ci.cancel();
    }
}

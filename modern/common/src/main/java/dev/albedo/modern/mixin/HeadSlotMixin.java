package dev.albedo.modern.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.albedo.modern.ModernHooks;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Player armor off: the layer of blocks, skulls, banners and other items in the head slot skips players, not mobs, armor
 * stands or mannequins. The priority puts the hook before those of other mods, so that they do not start what it stops.
 */
@Mixin(value = CustomHeadLayer.class, priority = 900)
public abstract class HeadSlotMixin {
    // Each selector names the descriptor so that it skips the bridge method.
    //? if >=1.21.9 {
    // Players and mannequins share AvatarRenderState, so the entity type tells them apart.
    @Inject(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;FF)V",
            require = 0, at = @At("HEAD"), cancellable = true)
    private void albedo$headSlot(PoseStack pose, net.minecraft.client.renderer.SubmitNodeCollector nodes, int light,
            net.minecraft.client.renderer.entity.state.LivingEntityRenderState state, float yRot, float xRot, CallbackInfo ci) {
        if (ModernHooks.hideHeadSlot(ModernHooks.isPlayer(state.entityType))) ci.cancel();
    }
    //?} elif >=1.21.2 {
    /*@Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;FF)V",
            require = 0, at = @At("HEAD"), cancellable = true)
    private void albedo$headSlot(PoseStack pose, net.minecraft.client.renderer.MultiBufferSource buffers, int light,
            net.minecraft.client.renderer.entity.state.LivingEntityRenderState state, float yRot, float xRot, CallbackInfo ci) {
        if (ModernHooks.hideHeadSlot(state instanceof net.minecraft.client.renderer.entity.state.PlayerRenderState)) ci.cancel();
    }
    *///?} else {
    /*@Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
            require = 0, at = @At("HEAD"), cancellable = true)
    private void albedo$headSlot(PoseStack pose, net.minecraft.client.renderer.MultiBufferSource buffers, int light,
            net.minecraft.world.entity.LivingEntity entity, float limbSwing, float limbSwingAmount, float partialTick, float age,
            float yRot, float xRot, CallbackInfo ci) {
        if (ModernHooks.hideHeadSlot(entity instanceof net.minecraft.world.entity.player.Player)) ci.cancel();
    }
    *///?}
}

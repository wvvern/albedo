package dev.albedo.modern.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.albedo.modern.ModernHooks;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The player whose armor or elytra draws, for the team look. Mixin puts the hooks of a higher priority after those of a lower
 * one, so that a mod which cancels the draw at its start does so before this sets a wearer that nothing would take back.
 */
//? if >=1.21.2 {
@Mixin(value = {HumanoidArmorLayer.class, net.minecraft.client.renderer.entity.layers.WingsLayer.class}, priority = 2000)
//?} else {
/*@Mixin(value = {HumanoidArmorLayer.class, net.minecraft.client.renderer.entity.layers.ElytraLayer.class}, priority = 2000)
*///?}
public abstract class ArmorWearerMixin {
    // Each selector names the descriptor so that it skips the bridge method.
    //? if >=1.21.9 {
    private static final String DRAW = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/HumanoidRenderState;FF)V";

    @Inject(method = DRAW, at = @At("HEAD"))
    private void albedo$wear(PoseStack pose, net.minecraft.client.renderer.SubmitNodeCollector nodes, int light,
            net.minecraft.client.renderer.entity.state.HumanoidRenderState state, float yRot, float xRot, CallbackInfo ci) {
        ModernHooks.wear(state);
    }
    //?} elif >=1.21.2 {
    /*private static final String DRAW = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/renderer/entity/state/HumanoidRenderState;FF)V";

    @Inject(method = DRAW, at = @At("HEAD"))
    private void albedo$wear(PoseStack pose, net.minecraft.client.renderer.MultiBufferSource buffers, int light,
            net.minecraft.client.renderer.entity.state.HumanoidRenderState state, float yRot, float xRot, CallbackInfo ci) {
        ModernHooks.wear(state);
    }
    *///?} else {
    /*private static final String DRAW = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V";

    @Inject(method = DRAW, at = @At("HEAD"))
    private void albedo$wear(PoseStack pose, net.minecraft.client.renderer.MultiBufferSource buffers, int light,
            net.minecraft.world.entity.LivingEntity entity, float limbSwing, float limbSwingAmount, float partialTick, float age,
            float yRot, float xRot, CallbackInfo ci) {
        ModernHooks.wear(entity);
    }
    *///?}

    @Inject(method = DRAW, at = @At("RETURN"))
    private void albedo$wearEnd(CallbackInfo ci) {
        ModernHooks.wear(null);
    }
}

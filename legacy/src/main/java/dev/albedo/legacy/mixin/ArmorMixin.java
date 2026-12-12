package dev.albedo.legacy.mixin;

import dev.albedo.legacy.Game;
import dev.albedo.legacy.LegacyHooks;
import dev.albedo.legacy.LegacyTeams;
import net.minecraft.client.renderer.entity.layers.LayerArmorBase;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Player armor off: the armor layer skips players, not mobs or armor stands. A team look replaces the dye of leather armor.
 * The low priority lets the redirect of another mod replace the one here without a conflict.
 */
@Mixin(value = LayerArmorBase.class, priority = 500)
public abstract class ArmorMixin {
    @Inject(method = "doRenderLayer", at = @At("HEAD"), cancellable = true)
    private void albedo$armor(EntityLivingBase entity, float limbSwing, float limbSwingAmount, float partialTicks, float age, float yaw,
            float pitch, float scale, CallbackInfo ci) {
        if (LegacyHooks.hideArmor(entity instanceof EntityPlayer)) ci.cancel();
    }

    @Redirect(method = Game.ARMOR_LAYER, require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/item/ItemArmor;getColor(Lnet/minecraft/item/ItemStack;)I"))
    private int albedo$dye(ItemArmor armor, ItemStack stack) {
        return LegacyTeams.dye(armor.getColor(stack));
    }
}

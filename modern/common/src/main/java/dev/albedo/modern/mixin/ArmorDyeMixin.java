package dev.albedo.modern.mixin;

import dev.albedo.modern.ModernHooks;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The dye of leather armor, which the game multiplies with the texture. */
//? if >=1.21.2 {
@Mixin(net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer.class)
public abstract class ArmorDyeMixin {
    // -1 is a layer without dye, and 0 is a layer that the game does not draw without dye.
    @Inject(method = "getColorForLayer", at = @At("RETURN"), cancellable = true, require = 0)
    //? if >=1.21.4 {
    private static void albedo$dye(net.minecraft.client.resources.model.EquipmentClientInfo.Layer layer, int dye,
            CallbackInfoReturnable<Integer> cir) {
    //?} else {
    /*private static void albedo$dye(net.minecraft.world.item.equipment.EquipmentModel.Layer layer, int dye, CallbackInfoReturnable<Integer> cir) {
    *///?}
        int color = cir.getReturnValue();
        if (color != -1 && color != 0) cir.setReturnValue(ModernHooks.armorDye(layer, color));
    }
}
//?} elif >=1.20.5 {
/*@Mixin(net.minecraft.world.item.component.DyedItemColor.class)
public abstract class ArmorDyeMixin {
    @Inject(method = "getOrDefault", at = @At("RETURN"), cancellable = true, require = 0)
    private static void albedo$dye(ItemStack stack, int undyed, CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(ModernHooks.armorDye(stack.getItem(), cir.getReturnValue()));
    }
}
*///?} else {
/*// The low priority lets the redirect of another mod replace these without a conflict.
@Mixin(value = net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer.class, priority = 500)
public abstract class ArmorDyeMixin {
    @Redirect(method = "renderArmorPiece", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/DyeableArmorItem;getColor(Lnet/minecraft/world/item/ItemStack;)I"))
    private int albedo$dye(net.minecraft.world.item.DyeableArmorItem item, ItemStack stack) {
        return ModernHooks.armorDye(item, item.getColor(stack));
    }

    // Forge and NeoForge call the interface.
    @Redirect(method = "renderArmorPiece", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/DyeableLeatherItem;getColor(Lnet/minecraft/world/item/ItemStack;)I"))
    private int albedo$leatherDye(net.minecraft.world.item.DyeableLeatherItem item, ItemStack stack) {
        return ModernHooks.armorDye(item, item.getColor(stack));
    }
}
*///?}

package dev.albedo.modern.mixin;

import dev.albedo.modern.ModernHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** The texture of armor and elytra, where the methods of all loaders that draw them make the render type. */
//? if >=1.21.11 {
@Mixin(net.minecraft.client.renderer.rendertype.RenderTypes.class)
//?} else {
/*@Mixin(net.minecraft.client.renderer.RenderType.class)
*///?}
public abstract class ArmorTextureMixin {
    //? if >=26.3 {
    @ModifyVariable(method = {"armorCutoutNoCull", "armorCutoutNoCullGlint"}, at = @At("HEAD"), argsOnly = true, require = 0)
    //?} else {
    /*@ModifyVariable(method = "armorCutoutNoCull", at = @At("HEAD"), argsOnly = true, require = 0)
    *///?}
    //? if >=1.21.11 {
    private static net.minecraft.resources.Identifier albedo$armor(net.minecraft.resources.Identifier texture) {
    //?} else {
    /*private static net.minecraft.resources.ResourceLocation albedo$armor(net.minecraft.resources.ResourceLocation texture) {
    *///?}
        return ModernHooks.armorTexture(texture);
    }
}

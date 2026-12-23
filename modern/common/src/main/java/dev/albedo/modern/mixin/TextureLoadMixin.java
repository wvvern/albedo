package dev.albedo.modern.mixin;

import dev.albedo.modern.ModernHooks;
//? if <26.4
/*import net.minecraft.server.packs.resources.ResourceManager;*/
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

//? if >=1.21.4 {
@Mixin(net.minecraft.client.renderer.texture.TextureContents.class)
public abstract class TextureLoadMixin {
    @Inject(method = "load", at = @At("RETURN"))
    //? if >=26.4 {
    private static void albedo$flatten(net.minecraft.server.packs.resources.ResourceProvider manager,
                                            net.minecraft.resources.Identifier location,
    //?} elif >=1.21.11 {
    /*private static void albedo$flatten(ResourceManager manager,
                                            net.minecraft.resources.Identifier location,
    *///?} else {
    /*private static void albedo$flatten(ResourceManager manager,
                                            net.minecraft.resources.ResourceLocation location,
    *///?}
                                            CallbackInfoReturnable<net.minecraft.client.renderer.texture.TextureContents> cir) {
        ModernHooks.processTexture(location, cir.getReturnValue().image());
    }
}
//?} else {
/*@Mixin(net.minecraft.client.renderer.texture.SimpleTexture.class)
public abstract class TextureLoadMixin {
    @org.spongepowered.asm.mixin.Shadow @org.spongepowered.asm.mixin.Final
    protected net.minecraft.resources.ResourceLocation location;

    // SimpleTexture.TextureImage is protected, so hook the private upload step that receives the image instead.
    @Inject(method = "doLoad", at = @At("HEAD"))
    private void albedo$flatten(com.mojang.blaze3d.platform.NativeImage image, boolean blur, boolean clamp,
                                     org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        ModernHooks.processTexture(location, image, (net.minecraft.client.renderer.texture.SimpleTexture) (Object) this, blur, clamp);
    }
}
*///?}

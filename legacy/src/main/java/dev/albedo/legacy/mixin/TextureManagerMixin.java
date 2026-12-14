package dev.albedo.legacy.mixin;

import dev.albedo.legacy.LegacyChroma;
import dev.albedo.legacy.LegacyHooks;
import dev.albedo.legacy.LegacyTeams;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The animated textures before each tick, the location of each downloaded skin and cape, the textures that the game deletes, and the team copies that it binds. */
@Mixin(TextureManager.class)
public abstract class TextureManagerMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void albedo$tick(CallbackInfo ci) {
        LegacyChroma.restore();
    }

    @Inject(method = "loadTexture", at = @At("HEAD"))
    private void albedo$loadTexture(ResourceLocation location, ITextureObject texture, CallbackInfoReturnable<Boolean> cir) {
        LegacyHooks.loadingTexture(location, texture);
    }

    @Inject(method = "deleteTexture", at = @At("HEAD"))
    private void albedo$deleteTexture(ResourceLocation location, CallbackInfo ci) {
        LegacyHooks.deletingTexture(location);
    }

    @ModifyVariable(method = "bindTexture", at = @At("HEAD"), argsOnly = true)
    private ResourceLocation albedo$teamTexture(ResourceLocation location) {
        return LegacyTeams.texture(location);
    }
}

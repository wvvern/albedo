package dev.albedo.legacy.mixin;

import dev.albedo.legacy.LegacyHooks;
import dev.albedo.legacy.SimpleTextureUpload;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.data.TextureMetadataSection;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;

@Mixin(SimpleTexture.class)
public abstract class SimpleTextureMixin extends AbstractTexture implements SimpleTextureUpload.State {
    @Shadow
    @Final
    protected ResourceLocation textureLocation;

    private boolean albedo$blur;
    private boolean albedo$clamp;
    private Object albedo$load;

    @Inject(method = "loadTexture", at = @At("HEAD"))
    private void albedo$resetFlags(IResourceManager resourceManager, CallbackInfo ci) {
        albedo$blur = false;
        albedo$clamp = false;
    }

    @Redirect(method = "loadTexture", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/texture/TextureUtil;readBufferedImage(Ljava/io/InputStream;)Ljava/awt/image/BufferedImage;"))
    private BufferedImage albedo$flatten(InputStream in) throws IOException {
        albedo$load = new Object();
        return LegacyHooks.processTexture((SimpleTexture) (Object) this, textureLocation, TextureUtil.readBufferedImage(in));
    }

    @Redirect(method = "loadTexture", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/resources/data/TextureMetadataSection;getTextureBlur()Z"))
    private boolean albedo$blurFlag(TextureMetadataSection meta) {
        albedo$blur = meta.getTextureBlur();
        return albedo$blur;
    }

    @Redirect(method = "loadTexture", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/resources/data/TextureMetadataSection;getTextureClamp()Z"))
    private boolean albedo$clampFlag(TextureMetadataSection meta) {
        albedo$clamp = meta.getTextureClamp();
        return albedo$clamp;
    }

    @Inject(method = "loadTexture", at = @At("RETURN"))
    private void albedo$uploaded(IResourceManager resourceManager, CallbackInfo ci) {
        LegacyHooks.textureUpload();
    }

    @Override
    public int albedo$glTextureId() {
        return glTextureId;
    }

    @Override
    public boolean albedo$blur() {
        return albedo$blur;
    }

    @Override
    public boolean albedo$clamp() {
        return albedo$clamp;
    }

    @Override
    public Object albedo$load() {
        return albedo$load;
    }
}

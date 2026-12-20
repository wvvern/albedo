package dev.albedo.legacy.mixin;

import dev.albedo.legacy.SpriteAnimation;
import dev.albedo.legacy.SpriteUpload;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.data.AnimationMetadataSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.awt.image.BufferedImage;

@Mixin(TextureAtlasSprite.class)
public abstract class TextureAtlasSpriteMixin implements SpriteAnimation {
    @Shadow
    protected int frameCounter;
    @Shadow
    private AnimationMetadataSection animationMetadata;

    @Inject(method = "loadSprite", at = @At("HEAD"))
    private void albedo$flatten(BufferedImage[] images, AnimationMetadataSection meta, CallbackInfo ci) {
        SpriteUpload.process((TextureAtlasSprite) (Object) this, images);
    }

    @Override
    public int albedo$frameCounter() {
        return frameCounter;
    }

    @Override
    public AnimationMetadataSection albedo$animation() {
        return animationMetadata;
    }
}

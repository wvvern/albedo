package dev.albedo.legacy;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;

import java.awt.image.BufferedImage;

public final class SpriteUpload {
    private SpriteUpload() {}

    public static BufferedImage process(TextureAtlasSprite sprite, BufferedImage strip) {
        if (OptiFine.isShadersSprite(sprite)) return strip;
        return LegacyHooks.processSprite(sprite.getIconName(), strip, SpriteFrames.uploadOf(sprite));
    }
}

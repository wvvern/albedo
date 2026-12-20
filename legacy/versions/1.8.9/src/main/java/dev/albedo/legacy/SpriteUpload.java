package dev.albedo.legacy;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;

import java.awt.image.BufferedImage;
import java.util.Arrays;

public final class SpriteUpload {
    private SpriteUpload() {}

    public static void process(TextureAtlasSprite sprite, BufferedImage[] images) {
        if (images == null || images.length == 0 || OptiFine.isShadersSprite(sprite)) return;
        BufferedImage changed = LegacyHooks.processSpriteIfChanged(sprite.getIconName(), images[0], SpriteFrames.uploadOf(sprite));
        if (changed != null) {
            images[0] = changed;
            // Clear custom resource-pack mipmaps so Minecraft regenerates them from the repainted level 0.
            Arrays.fill(images, 1, images.length, null);
        }
    }
}

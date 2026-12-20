package dev.albedo.legacy;

import dev.albedo.core.PixelBuffer;
import dev.albedo.core.texture.SpriteSlices;
import dev.albedo.core.texture.TextureStore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.data.AnimationMetadataSection;

import java.util.ArrayList;
import java.util.List;

final class SpriteFrames implements TextureStore.Upload {
    private final TextureAtlasSprite sprite;

    private SpriteFrames(TextureAtlasSprite sprite) {
        this.sprite = sprite;
    }

    static TextureStore.Upload uploadOf(TextureAtlasSprite sprite) {
        return new SpriteFrames(sprite);
    }

    @Override
    public boolean gpuHue() {
        return LegacyChroma.gpuHue();
    }

    @Override
    public boolean upload(PixelBuffer pixels) throws Exception {
        TextureMap atlas = atlas(sprite);
        if (atlas == null) return false; // a reload replaced it
        if (OptiFine.shadersUnknown()) throw new IllegalStateException("OptiFine shader state is unknown");
        int baseId = OptiFine.baseTextureId(atlas, atlas.getGlTextureId());
        if (baseId <= 0) throw new IllegalStateException("Invalid atlas base texture id: " + baseId);

        int w = sprite.getIconWidth();
        int h = sprite.getIconHeight();
        if (w <= 0 || h <= 0) throw new IllegalStateException("Invalid sprite size: " + w + "x" + h);
        int mipLevels = mipLevels(sprite);
        int[] strip = PixelBuffer.Heap.copyOf(pixels).argb();
        int count = sprite.getFrameCount();
        List<int[][]> baseFrames = new ArrayList<int[][]>(count);
        boolean triple = false;
        boolean sawFrame = false;
        for (int i = 0; i < count; i++) {
            int[][] existing = sprite.getFrameTextureData(i);
            if (existing == null) {
                baseFrames.add(null);
                continue;
            }
            boolean frameTriple = SpriteSlices.isTripleLayout(existing, w, h, mipLevels);
            if (!sawFrame) {
                triple = frameTriple;
                sawFrame = true;
            } else if (triple != frameTriple) {
                throw new IllegalStateException("Sprite " + sprite.getIconName() + " mixes 1x and 3x frames");
            }
            int[][] oneX = new int[mipLevels + 1][];
            oneX[0] = SpriteSlices.frameFromStrip(strip, w, h, i);
            int[][] baseMips = TextureUtil.generateMipmapData(mipLevels, w, oneX);
            validateBaseMips(baseMips, w, h, mipLevels);
            baseFrames.add(baseMips);
        }
        if (!sawFrame) throw new IllegalStateException("sprite " + sprite.getIconName() + " has no frames");

        TextureAtlasSprite single = OptiFine.spriteSingle(sprite);
        if (triple) {
            for (int i = 0; i < count; i++) {
                int[][] baseMips = baseFrames.get(i);
                if (baseMips != null) SpriteSlices.spliceBaseMips(baseMips, sprite.getFrameTextureData(i), w, h, mipLevels);
            }
        } else {
            sprite.setFramesTextureData(baseFrames);
            if (single != null) single.setFramesTextureData(new ArrayList<int[][]>(baseFrames));
        }

        int[][] current = frameAt(baseFrames, currentFrameIndex(sprite));
        LegacyGl.withTexture0(baseId, () -> {
            LegacyGl.resetUnpack();
            TextureUtil.uploadTextureMipmap(current, w, h, sprite.getOriginX(), sprite.getOriginY(), false, false);
        });
        if (!triple && single != null && !OptiFine.shaders() && OptiFine.multiTexture()) {
            int singleTexId = OptiFine.spriteTextureId(sprite);
            if (singleTexId > 0) {
                int[][] singleCurrent = frameAt(baseFrames, currentFrameIndex(single));
                LegacyGl.withTexture0(singleTexId, () -> {
                    LegacyGl.resetUnpack();
                    TextureUtil.uploadTextureMipmap(singleCurrent, single.getIconWidth(), single.getIconHeight(),
                            single.getOriginX(), single.getOriginY(), false, true);
                });
            }
        }
        return true;
    }

    private static TextureMap atlas(TextureAtlasSprite sprite) {
        TextureMap atlas = Minecraft.getMinecraft().getTextureMapBlocks();
        if (atlas == null || atlas.getAtlasSprite(sprite.getIconName()) != sprite) return null;
        // The new sprite goes into the colors that Albedo painted, which the Chroma pass copies at the start of the next frame.
        LegacyChroma.restore();
        return atlas;
    }

    private static int mipLevels(TextureAtlasSprite sprite) {
        for (int i = 0; i < sprite.getFrameCount(); i++) {
            int[][] frame = sprite.getFrameTextureData(i);
            if (frame != null) return frame.length - 1;
        }
        throw new IllegalStateException("sprite " + sprite.getIconName() + " has no frames");
    }

    private static void validateBaseMips(int[][] baseMips, int w, int h, int mipLevels) {
        if (baseMips == null || baseMips.length <= mipLevels) {
            throw new IllegalStateException("Missing generated base mipmaps");
        }
        for (int m = 0; m <= mipLevels; m++) {
            int expected = Math.max(1, w >> m) * Math.max(1, h >> m);
            if (baseMips[m] == null || baseMips[m].length != expected) {
                throw new IllegalStateException("Unexpected generated mip " + m + " length");
            }
        }
    }

    private static int currentFrameIndex(TextureAtlasSprite sprite) {
        SpriteAnimation a = (SpriteAnimation) sprite;
        AnimationMetadataSection animation = a.albedo$animation();
        int index = animation != null ? animation.getFrameIndex(a.albedo$frameCounter()) : a.albedo$frameCounter();
        if (index < 0 || index >= sprite.getFrameCount()) index = 0;
        return index;
    }

    private static int[][] frameAt(List<int[][]> frames, int index) {
        if (index >= 0 && index < frames.size()) {
            int[][] frame = frames.get(index);
            if (frame != null) return frame;
        }
        for (int[][] frame : frames) {
            if (frame != null) return frame;
        }
        throw new IllegalStateException("Sprite has no non-null frames");
    }
}

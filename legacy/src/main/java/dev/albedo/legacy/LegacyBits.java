package dev.albedo.legacy;

import dev.albedo.core.Albedo;
import dev.albedo.core.PixelBuffer;
import dev.albedo.core.texture.BitAtlases;
import dev.albedo.core.texture.ChromaFrames;
import dev.albedo.core.texture.ParticleTints;
import dev.albedo.core.texture.SpriteSlices;
import dev.albedo.core.texture.TextureKey;
import dev.albedo.legacy.mixin.TextureMapAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.ResourceLocation;

import java.util.Collection;

final class LegacyBits {
    private static final ResourceLocation COPY = new ResourceLocation(Albedo.MOD_ID, "bits");
    private static final Backend BACKEND = new Backend();
    private static final BitAtlases<TextureMap> ATLASES = new BitAtlases<TextureMap>(BACKEND);
    static final ParticleTints<Object> TINTS = new ParticleTints<Object>(LegacyBits::key, LegacyBits::chroma);
    private static final TextureKey[] SHEET = ParticleTints.cells("minecraft:textures/particle/particles.png");
    static final TextureKey EXPLOSION = ParticleTints.cells("minecraft:textures/entity/explosion.png")[0];
    static final TextureKey SWEEP = ParticleTints.cells("minecraft:textures/entity/sweep.png")[0];

    private LegacyBits() {}

    static void frameStart() {
        Albedo.updateBits(ATLASES, LegacyChroma::atlases);
        TINTS.gpuHue(LegacyChroma.gpuHue());
    }

    static void frameEnd() {
        TINTS.end();
    }

    private static TextureKey key(Object source) {
        if (source instanceof TextureKey) return (TextureKey) source;
        return ParticleTints.key(((TextureAtlasSprite) source).getIconName(), BACKEND.texture != null);
    }

    private static boolean chroma(Object source) {
        return source instanceof TextureAtlasSprite && (BACKEND.texture != null || LegacyChroma.gpuHue());
    }

    static TextureKey cell(int x, int y) {
        return SHEET[(y * 16 + x) & 255];
    }

    static ResourceLocation texture(ResourceLocation location) {
        return BACKEND.texture != null && Game.blocksTexture().equals(location) ? COPY : location;
    }

    private static final class Backend implements BitAtlases.Backend<TextureMap> {
        private DynamicTexture texture;
        private int width;

        @Override
        public ChromaFrames.Size size(TextureMap atlas) {
            if (sprites(atlas).isEmpty()) return null;
            ChromaFrames.Size size = LegacyChromaTarget.sizeOf(0, atlas);
            return size.present() ? size : null;
        }

        @Override
        public Object layout(TextureMap atlas) {
            return LegacyChroma.layout(atlas);
        }

        private static Collection<TextureAtlasSprite> sprites(TextureMap atlas) {
            return ((TextureMapAccessor) atlas).albedo$sprites().values();
        }

        @Override
        public void sprites(Object id, TextureMap atlas, BitAtlases.Sprites out) {
            for (TextureAtlasSprite sprite : sprites(atlas)) {
                out.sprite(sprite.getIconName(), () -> pixels(sprite), sprite.getOriginX(), sprite.getOriginY(), sprite.getIconWidth(),
                        sprite.getIconHeight(), 0);
            }
        }

        private static PixelBuffer pixels(TextureAtlasSprite sprite) {
            int w = sprite.getIconWidth(), h = sprite.getIconHeight();
            int[][] frame = sprite.getFrameCount() == 0 ? null : sprite.getFrameTextureData(0);
            int[] base = SpriteSlices.basePixels(frame, w, h);
            return base == null ? new PixelBuffer.Heap(0, 0) : new PixelBuffer.Heap(w, h, base);
        }

        @Override
        public void upload(Object id, int newWidth, int height, int[] argb) {
            if (texture == null || width != newWidth || texture.getTextureData().length != argb.length) {
                drop(id);
                texture = new DynamicTexture(newWidth, height);
                width = newWidth;
                Minecraft.getMinecraft().getTextureManager().loadTexture(COPY, texture);
            }
            System.arraycopy(argb, 0, texture.getTextureData(), 0, argb.length);
            texture.updateDynamicTexture();
        }

        @Override
        public void drop(Object id) {
            if (texture != null) Minecraft.getMinecraft().getTextureManager().deleteTexture(COPY);
            texture = null;
            TINTS.clear();
        }
    }
}

package dev.albedo.legacy;

import dev.albedo.core.Albedo;
import dev.albedo.core.PixelBuffer;
import dev.albedo.core.texture.BitAtlases;
import dev.albedo.core.texture.ChromaFrames;
import dev.albedo.core.texture.ParticleTints;
import dev.albedo.core.texture.TextureKey;
import dev.albedo.legacy.mixin.TextureMapAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.ResourceLocation;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;

/**
 * Twin of modern {@code ParticleBits}: the copy of the block atlas, which also has the items, for the particles that draw
 * bits of it, and the colors of the particles.
 */
final class LegacyBits {
    private static final ResourceLocation COPY = new ResourceLocation(Albedo.MOD_ID, "bits");
    private static final Backend BACKEND = new Backend();
    private static final BitAtlases<TextureMap> ATLASES = new BitAtlases<TextureMap>(BACKEND);
    /** By the sprite of a particle, or by the key that {@code Game.particleKey} gives for a particle without one. */
    static final ParticleTints<Object> TINTS = new ParticleTints<Object>(LegacyBits::key, LegacyBits::chroma);
    /** The textures without a sprite, where one key stands for each frame of an explosion and of a sweep. */
    private static final TextureKey[] SHEET = ParticleTints.cells("minecraft:textures/particle/particles.png");
    static final TextureKey EXPLOSION = ParticleTints.cells("minecraft:textures/entity/explosion.png")[0];
    static final TextureKey SWEEP = ParticleTints.cells("minecraft:textures/entity/sweep.png")[0];

    private LegacyBits() {}

    static void frameStart() {
        Albedo.updateBits(ATLASES, LegacyBits::atlases);
        TINTS.gpuHue(LegacyChroma.gpuHue());
    }

    static void frameEnd() {
        TINTS.end();
    }

    private static TextureKey key(Object source) {
        if (source instanceof TextureKey) return (TextureKey) source;
        return ParticleTints.key(((TextureAtlasSprite) source).getIconName(), BACKEND.texture != null);
    }

    /** Whether Chroma can be in a source: not in the cells of the sheets, which only the CPU paints. */
    private static boolean chroma(Object source) {
        return source instanceof TextureAtlasSprite && (BACKEND.texture != null || LegacyChroma.gpuHue());
    }

    /** The key of a cell of the particle sheet. */
    static TextureKey cell(int x, int y) {
        return SHEET[(y * 16 + x) & 255];
    }

    /** The location of the copy for the block atlas, or the same location when it is another texture or there is no copy. */
    static ResourceLocation texture(ResourceLocation location) {
        return BACKEND.texture != null && Game.blocksTexture().equals(location) ? COPY : location;
    }

    private static Map<Object, TextureMap> atlases() {
        TextureMap atlas = Minecraft.getMinecraft().getTextureMapBlocks();
        return atlas == null ? Collections.<Object, TextureMap>emptyMap() : Collections.<Object, TextureMap>singletonMap(COPY, atlas);
    }

    private static final class Backend implements BitAtlases.Backend<TextureMap> {
        private DynamicTexture texture;
        private int width;

        @Override
        public ChromaFrames.Size size(TextureMap atlas) {
            if (sprites(atlas).isEmpty()) return null;
            ChromaFrames.Size size = LegacyChromaTarget.sizeOf(0, atlas.getGlTextureId());
            return size != null && size.present() ? size : null;
        }

        /** The first sprite but not the missing one, which lives as long as the map, so that a reload changes the token. */
        @Override
        public Object layout(TextureMap atlas) {
            for (TextureAtlasSprite sprite : sprites(atlas)) if (sprite != atlas.getMissingSprite()) return sprite;
            return atlas;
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
            return frame == null || frame[0].length != w * h ? new PixelBuffer.Heap(0, 0) : new PixelBuffer.Heap(w, h, frame[0].clone());
        }

        @Override
        public void upload(Object id, int newWidth, int height, int[] argb) {
            if (texture == null || width != newWidth || texture.getTextureData().length != argb.length) {
                drop(id);
                texture = new DynamicTexture(newWidth, height);
                width = newWidth;
                Minecraft.getMinecraft().getTextureManager().loadTexture(COPY, texture);
                TINTS.clear();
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

package dev.albedo.modern;

import com.mojang.blaze3d.platform.NativeImage;
import dev.albedo.core.Albedo;
import dev.albedo.core.ChromaHost;
import dev.albedo.core.PixelBuffer;
import dev.albedo.core.texture.AtlasPaths;
import dev.albedo.core.texture.BitAtlases;
import dev.albedo.core.texture.ChromaFrames;
import dev.albedo.core.texture.ParticleTints;
import dev.albedo.core.texture.TextureKey;
import dev.albedo.modern.mixin.TextureAtlasAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** The copies of the item and block atlases that the particles draw bits of, as textures of the game, and the colors of the particles. */
final class ParticleBits {
    /** The location of the copy for the location of each atlas that has one. */
    private static final Map<Object, Object> COPIES = new HashMap<>();
    private static final BitAtlases<TextureAtlas> ATLASES = new BitAtlases<>(new Backend());
    static final ParticleTints<TextureAtlasSprite> TINTS = new ParticleTints<>(ParticleBits::key, ParticleBits::chroma);

    private ParticleBits() {}

    static void frameStart() {
        Albedo.updateBits(ATLASES, ParticleBits::atlases);
        TINTS.gpuHue(ChromaHost.INSTANCE.running());
    }

    static void frameEnd() {
        TINTS.end();
    }

    private static TextureKey key(TextureAtlasSprite sprite) {
        Object atlas = atlas(sprite);
        return ParticleTints.key(AtlasPaths.spriteLocation(String.valueOf(atlas), SpriteAccess.of(sprite).name()), COPIES.containsKey(atlas));
    }

    private static boolean chroma(TextureAtlasSprite sprite) {
        return COPIES.containsKey(atlas(sprite)) || ChromaHost.INSTANCE.running();
    }

    private static Object atlas(TextureAtlasSprite sprite) {
        //? if >=1.19.3 {
        return sprite.atlasLocation();
        //?} else {
        /*return sprite.atlas().location();
        *///?}
    }

    /** The location of the copy of an atlas, or the same location when it has none. */
    @SuppressWarnings("unchecked") // both have the location class of the game version
    static <T> T texture(T location) {
        Object copy = COPIES.get(location);
        return copy == null ? location : (T) copy;
    }

    private static Map<Object, TextureAtlas> atlases() {
        Map<Object, TextureAtlas> out = new LinkedHashMap<>();
        add(out, TextureAtlas.LOCATION_BLOCKS);
        //? if >=1.21.11 {
        add(out, TextureAtlas.LOCATION_ITEMS);
        //?}
        return out;
    }

    private static void add(Map<Object, TextureAtlas> out, Object location) {
        AbstractTexture texture = TextureUploads.registered(location);
        if (texture instanceof TextureAtlas) out.put(location, (TextureAtlas) texture);
    }

    private static final class Backend implements BitAtlases.Backend<TextureAtlas> {
        private final Map<Object, DynamicTexture> textures = new HashMap<>();

        @Override
        public ChromaFrames.Size size(TextureAtlas atlas) {
            return sprites(atlas).isEmpty() ? null : ChromaAtlases.size(atlas);
        }

        /** The first sprite, because before 1.19.3 a reload puts new sprites into the same map. */
        @Override
        public Object layout(TextureAtlas atlas) {
            Collection<TextureAtlasSprite> sprites = sprites(atlas);
            return sprites.isEmpty() ? atlas : sprites.iterator().next();
        }

        private static Collection<TextureAtlasSprite> sprites(TextureAtlas atlas) {
            return ((TextureAtlasAccessor) atlas).albedo$texturesByName().values();
        }

        @Override
        public void sprites(Object id, TextureAtlas atlas, BitAtlases.Sprites out) {
            int width = ChromaAtlases.size(atlas).width;
            for (TextureAtlasSprite sprite : sprites(atlas)) {
                SpriteAccess access = SpriteAccess.of(sprite);
                out.sprite(AtlasPaths.spriteLocation(String.valueOf(id), access.name()), () -> pixels(access.image()),
                        SpriteAccess.x(sprite), SpriteAccess.y(sprite), access.width(), access.height(), SpriteAccess.padding(sprite, width));
            }
        }

        private static PixelBuffer pixels(NativeImage image) {
            return NativeImagePixels.supports(image) ? new NativeImagePixels(image) : new PixelBuffer.Heap(0, 0);
        }

        @Override
        public void upload(Object id, int width, int height, int[] argb) {
            DynamicTexture texture = textures.get(id);
            if (texture == null || texture.getPixels().getWidth() != width || texture.getPixels().getHeight() != height) {
                drop(id);
                NativeImage pixels = new NativeImage(width, height, false);
                //? if >=1.21.5 {
                texture = new DynamicTexture(() -> "Albedo particle bits", pixels);
                //?} else {
                /*texture = new DynamicTexture(pixels);
                *///?}
                textures.put(id, texture);
                Minecraft.getInstance().getTextureManager().register(ModIds.id(path(id)), texture);
                COPIES.put(id, ModIds.id(path(id)));
                TINTS.clear();
            }
            TextureUploads.write(new PixelBuffer.Heap(width, height, argb), texture.getPixels());
            texture.upload();
        }

        private static String path(Object id) {
            String name = String.valueOf(id);
            return "bits/" + name.substring(name.lastIndexOf('/') + 1);
        }

        @Override
        public void drop(Object id) {
            Object copy = COPIES.remove(id);
            if (copy != null) {
                TextureUploads.unregister(copy);
                TINTS.clear();
            }
            DynamicTexture texture = textures.remove(id);
            if (texture != null) texture.close();
        }
    }
}

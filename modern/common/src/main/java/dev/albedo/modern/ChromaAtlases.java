package dev.albedo.modern;

import dev.albedo.core.ChromaHost;
import dev.albedo.core.texture.ChromaFrames;
import dev.albedo.modern.mixin.TextureAtlasAccessor;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** The Chroma pass of the atlas sprites on the GPU of each modern version, with the schedule of {@link ChromaFrames}. */
final class ChromaAtlases {
    private static final ChromaBackend BACKEND = backend();

    private static ChromaBackend backend() {
        //? if gl_fixed {
        /*return new FixedChromaPass();
        *///?}
        //? if renderpearl {
        return new ChromaPass();
        //?} elif device_chroma {
        /*return new PrecompiledChromaPass();
        *///?} elif gl_chroma {
        /*return new GlChromaPass();
        *///?}
    }

    /** The atlases whose sprites can have their hue from the pass, by location, which the sprite loaders add on worker threads. */
    private static final Set<Object> ATLASES = ConcurrentHashMap.newKeySet();
    private static final ChromaFrames<TextureAtlas> FRAMES = new ChromaFrames<>(BACKEND, ChromaHost.INSTANCE);

    /** The moving sprites of each atlas by its location, as the last build of its texels found them. */
    private static final Map<String, Set<TextureAtlasSprite>> MOVING = new HashMap<>();

    private ChromaAtlases() {}

    /** Whether the pass adds the hue of the moving sprites of an atlas, which also keeps the atlas for the pass. */
    static boolean gpuHue(Object atlas) {
        ATLASES.add(atlas);
        return FRAMES.gpuHue();
    }

    /** Whether Chroma moves at all. */
    static boolean gpuHue() {
        return FRAMES.gpuHue();
    }

    /** The size of the texture of an atlas, or null when it is not there yet. */
    static ChromaFrames.Size size(TextureAtlas atlas) {
        return BACKEND.size(atlas);
    }

    /**
     * A token that a reload changes, which can upload an atlas of the same size into the same GL texture: the first sprite,
     * because before 1.19.3 a reload puts the new sprites into the same map.
     */
    static Object layout(TextureAtlas atlas) {
        Collection<TextureAtlasSprite> sprites = ((TextureAtlasAccessor) atlas).albedo$texturesByName().values();
        return sprites.isEmpty() ? atlas : sprites.iterator().next();
    }

    /** True while the pass moves the colors of some atlas, so that the screens draw item icons again in each frame. */
    static boolean moving() {
        return FRAMES.moving();
    }

    static void movingSprites(String atlas, Set<TextureAtlasSprite> sprites) {
        MOVING.put(atlas, sprites);
    }

    /** Whether the pass moves colors of a sprite. */
    static boolean moves(TextureAtlasSprite sprite) {
        if (!moving()) return false;
        for (Set<TextureAtlasSprite> sprites : MOVING.values()) {
            if (sprites.contains(sprite)) return true;
        }
        return false;
    }

    /** Draws the colors of this frame into the atlases, on the render thread before the frame draws anything. */
    static void frameStart() {
        FRAMES.frameStart(ChromaAtlases::atlases);
    }

    /** The end of a frame, after the harness saw it. */
    static void frameEnd() {
        FRAMES.frameEnd();
    }

    /** Gives the atlases back their painted colors before Albedo or the game writes new sprites into them. */
    static void restore() {
        FRAMES.restore();
    }

    /** The kept atlases that the texture manager has as atlases now, by location. */
    private static Map<Object, TextureAtlas> atlases() {
        Map<Object, TextureAtlas> out = new LinkedHashMap<>();
        for (Object id : ATLASES) {
            AbstractTexture texture = TextureUploads.registered(id);
            if (texture instanceof TextureAtlas) out.put(id, (TextureAtlas) texture);
        }
        return out;
    }
}

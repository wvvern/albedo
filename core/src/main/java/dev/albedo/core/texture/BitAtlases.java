package dev.albedo.core.texture;

import dev.albedo.core.PixelBuffer;
import dev.albedo.core.Policy;
import dev.albedo.core.config.Appearance;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/**
 * A second copy of each item and block atlas for the particles that draw bits of it (snowball hits, crumbs, block breaking),
 * with the same layout and with the sprites in the look of the particles, so that the items and blocks keep their own look.
 * The adapter binds the copy in place of the atlas while the game draws particles.
 *
 * @param <A> the atlas type of the game
 */
public final class BitAtlases<A> {
    /** The most pixels of one copy, which is 128 MiB, as the copy needs that much again in memory and on the GPU. */
    static final long MAX_PIXELS = 32L << 20;

    /** Takes each sprite of an atlas. */
    public interface Sprites {
        /**
         * @param location the name that {@code Albedo.processTexture} got for the sprite
         * @param image the pixels that the sprite has now with each frame, for a sprite whose original the store does not keep
         * @param x the first column of the sprite in the atlas, with its border
         * @param y the first row of the sprite in the atlas, with its border
         * @param w the width of one frame
         * @param h the height of one frame
         * @param border the width of the border of repeated edge pixels
         */
        void sprite(String location, Supplier<? extends PixelBuffer> image, int x, int y, int w, int h, int border);
    }

    public interface Backend<T> {
        /** The size of the atlas texture, or null when the game did not upload it yet. */
        ChromaFrames.Size size(T atlas);

        /** An object that a reload replaces, also when the new atlas has the same size. */
        Object layout(T atlas);

        void sprites(Object id, T atlas, Sprites out);

        /** Makes or replaces the copy of an atlas from ARGB pixels, row by row from the top. */
        void upload(Object id, int width, int height, int[] argb);

        /** Frees the copy of an atlas, if there is one, so that the particles use the atlas again. */
        void drop(Object id);
    }

    private final Backend<A> backend;
    /** The layout of each atlas that this class looked at, which also has the atlases without a copy. */
    private final Map<Object, Object> layouts = new HashMap<Object, Object>();
    private Policy painted = Policy.DISABLED;
    private boolean broken;

    public BitAtlases(Backend<A> backend) {
        this.backend = backend;
    }

    /** Makes, replaces or frees the copies when the settings or the atlases changed, and does nothing in other frames. */
    public void update(Policy policy, TextureStore store, Supplier<? extends Map<Object, ? extends A>> atlases,
                       BiConsumer<String, Throwable> warn) {
        if (!policy.recolorsItemBits()) {
            broken = false; // switching off and on again tries again
            close();
            return;
        }
        if (broken) return;
        try {
            boolean changed = policy != painted && !policy.sameTextures(painted);
            painted = policy;
            Map<Object, ? extends A> live = atlases.get();
            keep(live.keySet());
            for (Map.Entry<Object, ? extends A> e : live.entrySet()) {
                Object layout = backend.layout(e.getValue());
                if (!changed && layouts.get(e.getKey()) == layout) continue;
                // Known before the build, so that a build that fails halfway still frees its copy.
                layouts.put(e.getKey(), layout);
                build(e.getKey(), e.getValue(), policy, store, warn);
            }
        } catch (RuntimeException | OutOfMemoryError e) { // the pixels of a large atlas can be too much for a small heap
            broken = true;
            warn.accept("Cannot recolor the item and block bits", e);
            close();
        }
    }

    private void build(Object id, A atlas, Policy policy, TextureStore store, BiConsumer<String, Throwable> warn) {
        ChromaFrames.Size size = backend.size(atlas);
        if (size == null) {
            drop(id); // and the next frame looks again
            return;
        }
        if ((long) size.width * size.height > MAX_PIXELS) {
            backend.drop(id);
            warn.accept("The item and block bits keep their look, because the atlas is too large: " + size.width + "x" + size.height, null);
            return;
        }
        int[] argb = new int[size.width * size.height];
        backend.sprites(id, atlas, (location, image, x, y, w, h, border) -> {
            if (w <= 0 || h <= 0) return;
            PixelBuffer.Heap kept = store.original(location);
            PixelBuffer.Heap pixels = kept != null ? kept : PixelBuffer.Heap.copyOf(image.get());
            // A sprite whose original the store does not keep already has its own look.
            if (kept != null || !look(Layout.of(location).asParticle(), policy).isOriginal()) paint(location, policy, pixels);
            ChromaTexels.place(firstFrame(pixels, w, h), w, h, border, argb, size.width, size.height, x, y);
        });
        backend.upload(id, size.width, size.height, argb);
    }

    /** Gives a sprite the look of the particle with its name, or its own look when the particles leave it alone. */
    static void paint(String location, Policy policy, PixelBuffer pixels) {
        Layout own = Layout.of(location), particle = own.asParticle();
        Layout layout = look(particle, policy).isOriginal() ? own : particle;
        // The GPU pass does not reach the copy, so moving Chroma colors stand still, which the CPU paints.
        layout.paint(Collections.singletonList(still(look(layout, policy))), pixels, true);
    }

    private static Appearance look(Layout layout, Policy policy) {
        return layout.looks(policy).get(0);
    }

    private static Appearance still(Appearance a) {
        return a.withEffects(a.bevel(), a.outline(), a.chroma().withSpeed(0));
    }

    /** The first frame of an image, scaled when the atlas has the sprite in a different size. */
    private static int[] firstFrame(PixelBuffer.Heap image, int w, int h) {
        int iw = image.width(), ih = image.height();
        int[] out = new int[w * h];
        if (iw == 0 || ih == 0) return out;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) out[y * w + x] = image.getArgb(iw < w ? x * iw / w : x, ih < h ? y * ih / h : y);
        }
        return out;
    }

    private void drop(Object id) {
        layouts.remove(id);
        backend.drop(id);
    }

    private void close() {
        painted = Policy.DISABLED;
        keep(Collections.emptySet());
    }

    /** Frees the copies of all other atlases. */
    private void keep(Set<?> live) {
        for (Object id : new ArrayList<Object>(layouts.keySet())) if (!live.contains(id)) drop(id);
    }
}

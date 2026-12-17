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

public final class BitAtlases<A> {
    static final long MAX_PIXELS = 32L << 20;

    public interface Sprites {
        void sprite(String location, Supplier<? extends PixelBuffer> image, int x, int y, int w, int h, int border);
    }

    public interface Backend<T> {
        ChromaFrames.Size size(T atlas);

        Object layout(T atlas);

        void sprites(Object id, T atlas, Sprites out);

        void upload(Object id, int width, int height, int[] argb);

        void drop(Object id);
    }

    private final Backend<A> backend;
    private final Map<Object, Object> layouts = new HashMap<Object, Object>();
    private Policy painted = Policy.DISABLED;
    private boolean broken;

    public BitAtlases(Backend<A> backend) {
        this.backend = backend;
    }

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

    private void keep(Set<?> live) {
        for (Object id : new ArrayList<Object>(layouts.keySet())) if (!live.contains(id)) drop(id);
    }
}

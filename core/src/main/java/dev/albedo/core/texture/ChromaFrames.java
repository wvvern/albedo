package dev.albedo.core.texture;

import dev.albedo.core.DevMode;
import dev.albedo.core.config.Chroma;
import dev.albedo.core.shader.ShaderState;
import dev.albedo.core.sky.SkyClock;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The frame schedule of the GPU pass of Chroma on the render thread, with the GPU work of the adapter in a {@link Backend}:
 * at the start of a frame the pass draws the hue of each moving texel into the atlas textures. The colors stay there until
 * the game or Albedo writes into an atlas, which calls {@link #restore} first, so that they always write into the colors that
 * Albedo painted.
 *
 * @param <A> the atlas type of the game
 */
public final class ChromaFrames<A> {
    private static final double BYTES_PER_MIB = 1048576.0;

    public interface Host extends ChromaTexels.Source {
        boolean running();

        void stopGpu();

        void frameDrawn(double seconds);

        int texturePaints();

        void info(String message);

        void warn(String message, Throwable error);
    }

    /** One atlas texture with its pristine copy and Chroma texels on the GPU. */
    public interface Target<T> extends AutoCloseable {
        boolean sameTexture(T atlas);

        void texels(ChromaTexels.Level[] levels);

        /** Copies each mip level of the atlas, which has the painted colors, into the pristine copy. */
        void keep();

        /** Writes the moving pixels with their hue turned from the pristine copy into the atlas. */
        void recolor(float[] turns);

        /** Restores the pristine copy back into each mip level of the atlas. */
        void restore();

        long bytes();

        @Override
        void close();
    }

    public interface Backend<T> {
        ShaderState compile();

        Size size(T atlas);

        Target<T> create(T atlas, Size size);

        /** Identity token that changes whenever the atlas sprite layout changes. */
        Object layout(T atlas);

        void sprites(String atlasName, T atlas, ChromaTexels.Atlas texels);

        /** How many texels beside a sprite the game can read in each mip level, see {@link ChromaTexels.Atlas#levels}. */
        default int reach() {
            return ChromaTexels.Atlas.WHOLE_BORDER;
        }
    }

    public static final class Size {
        public final int width;
        public final int height;
        public final int levels;

        public Size(int width, int height, int levels) {
            this.width = width;
            this.height = height;
            this.levels = levels;
        }

        public static Size clamped(int width, int height, int maxLevelPlusOne) {
            return new Size(width, height, ChromaTexels.mipLevels(width, height, maxLevelPlusOne));
        }

        public boolean present() {
            return width > 0 && height > 0;
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof Size)) return false;
            Size s = (Size) o;
            return width == s.width && height == s.height && levels == s.levels;
        }

        @Override
        public int hashCode() {
            return (width * 31 + height) * 31 + levels;
        }
    }

    /** An atlas that shows turned colors, as it was when the pass drew them. */
    private static final class Shown<A> {
        final A atlas;
        final Object layout;

        Shown(A atlas, Object layout) {
            this.atlas = atlas;
            this.layout = layout;
        }
    }

    private enum Pass { IDLE, RECOLORED, BROKEN }

    private final Backend<A> backend;
    private final Host host;
    private final Map<Object, Target<A>> targets = new HashMap<Object, Target<A>>();
    private final Map<Object, Object> layouts = new HashMap<Object, Object>();
    private final Map<Target<A>, Shown<A>> shown = new LinkedHashMap<Target<A>, Shown<A>>();
    private final float[] turns = new float[Chroma.TURN_FLOATS];
    private Pass pass = Pass.IDLE;
    private int paints;
    private int reach;
    private boolean texelsStale = true;
    private double seconds;

    public ChromaFrames(Backend<A> backend, Host host) {
        this.backend = backend;
        this.host = host;
    }

    public boolean gpuHue() {
        return pass != Pass.BROKEN && host.running();
    }

    public boolean broken() {
        return pass == Pass.BROKEN;
    }

    public boolean moving() {
        return !targets.isEmpty();
    }

    public void frameStart(Supplier<? extends Map<Object, ? extends A>> atlases) {
        if (pass == Pass.BROKEN) return;
        if (!host.running()) {
            close();
            return;
        }
        long start = DevMode.enabled() ? System.nanoTime() : 0;
        try {
            int now = host.texturePaints(), reachNow = backend.reach();
            boolean changed = texelsStale || now != paints || reachNow != reach;
            paints = now;
            reach = reachNow;
            texelsStale = false;
            // Other texels can move now, and those of the last frame would keep their turned colors.
            if (changed) restore();
            Map<Object, ? extends A> live = atlases.get();
            drop(live);
            for (Map.Entry<Object, ? extends A> e : live.entrySet()) {
                Object id = e.getKey();
                A atlas = e.getValue();
                Target<A> target = targets.get(id);
                boolean newLayout = layouts.get(id) != backend.layout(atlas);
                if (changed || newLayout || target != null && !target.sameTexture(atlas)) build(id, atlas);
            }
            if (targets.isEmpty()) return;
            ShaderState shader = backend.compile();
            if (shader.dead()) throw new IllegalStateException("the Chroma shader does not compile");
            if (!shader.usable()) return;
            seconds = SkyClock.longSeconds();
            Chroma.turns(seconds, turns);
            if (DevMode.enabled()) DevMode.hooks().chromaRecolorBegin();
            to(Pass.RECOLORED);
            for (Map.Entry<Object, Target<A>> e : targets.entrySet()) {
                Target<A> target = e.getValue();
                A atlas = live.get(e.getKey());
                if (!shows(target)) target.keep();
                target.recolor(turns);
                shown.put(target, new Shown<A>(atlas, layouts.get(e.getKey())));
            }
            if (DevMode.enabled()) DevMode.hooks().chromaRecolorEnd();
        } catch (RuntimeException e) {
            stop(e);
        }
        if (DevMode.enabled()) DevMode.hooks().chromaRecolorCpu(System.nanoTime() - start);
    }

    /** The end of a frame, which leaves the turned colors in the atlases for the next one. */
    public void frameEnd() {
        host.frameDrawn(pass == Pass.RECOLORED ? seconds : SkyClock.longSeconds());
        if (DevMode.enabled()) DevMode.hooks().chromaFrameEnd(targets);
    }

    /**
     * Gives the atlases back their painted colors, before the game or Albedo writes into them. A write of another mod is lost if it comes
     * after a frame and before the textures tick.
     */
    public void restore() {
        if (shown.isEmpty()) return;
        to(Pass.IDLE);
        List<Target<A>> done = new ArrayList<Target<A>>(shown.keySet());
        try {
            for (Target<A> target : done) {
                if (shows(target)) target.restore();
            }
        } catch (RuntimeException e) {
            shown.clear();
            stop(e);
        }
        shown.clear();
    }

    /** Whether the atlas still has the colors that the pass drew, and not new sprites or no texture after a reload. */
    private boolean shows(Target<A> target) {
        Shown<A> s = shown.get(target);
        return s != null && target.sameTexture(s.atlas) && backend.layout(s.atlas) == s.layout;
    }

    private void to(Pass next) {
        if (pass != Pass.BROKEN) pass = next;
    }

    private void drop(Map<Object, ? extends A> live) {
        for (Iterator<Map.Entry<Object, Target<A>>> it = targets.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Object, Target<A>> e = it.next();
            if (live.containsKey(e.getKey())) continue;
            it.remove();
            close(e.getValue());
        }
        layouts.keySet().retainAll(live.keySet());
    }

    private void build(Object id, A atlas) {
        Target<A> old = targets.remove(id);
        try {
            buildTarget(id, atlas, old);
        } finally {
            // The old target closes here unless the atlas keeps it, also when a step throws.
            if (old != null && targets.get(id) != old) close(old);
        }
    }

    private void buildTarget(Object id, A atlas, Target<A> old) {
        layouts.put(id, backend.layout(atlas));
        Size size = backend.size(atlas);
        if (size == null) {
            texelsStale = true;
            return;
        }
        ChromaTexels.Atlas texels = new ChromaTexels.Atlas(size.width, size.height, host);
        String name = String.valueOf(id);
        backend.sprites(name, atlas, texels);
        if (!texels.moving()) return;
        if (backend.compile().dead()) throw new IllegalStateException("the Chroma shader does not compile");
        ChromaTexels.Level[] levels = texels.levels(size.levels, reach);
        Target<A> target = old;
        if (target == null || !target.sameTexture(atlas)) {
            target = backend.create(atlas, size);
            host.info(String.format(Locale.ROOT, "Moves the Chroma colors of %s on the GPU: %dx%d with %d mip levels, %.1f MiB",
                    name, size.width, size.height, size.levels, target.bytes() / BYTES_PER_MIB));
        }
        targets.put(id, target);
        target.texels(levels);
    }

    private void stop(RuntimeException e) {
        to(Pass.BROKEN);
        host.warn("Cannot move the Chroma colors on the GPU. Chroma is off.", e);
        close();
        host.stopGpu();
    }

    private void close(Target<A> target) {
        shown.remove(target);
        target.close();
    }

    private void close() {
        restore();
        for (Target<A> target : targets.values()) target.close();
        targets.clear();
        layouts.clear();
        texelsStale = true;
    }
}

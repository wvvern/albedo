package dev.albedo.core.texture;

import dev.albedo.core.DevMode;
import dev.albedo.core.config.Chroma;
import dev.albedo.core.shader.ShaderState;
import dev.albedo.core.sky.SkyClock;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The frame schedule of the GPU pass of Chroma on the render thread, with the GPU work of the adapter in a {@link Backend}:
 * at the start of a frame the pass draws the hue of each moving texel into the atlas textures, and at the end of the frame
 * the atlases get back the colors that Albedo painted, so that the game and Albedo always write into those colors.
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

        void texels(int[][] levels);

        /** Copies each mip level into the pristine backup, then writes hue-shifted pixels into the atlas. */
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

    private enum Pass { IDLE, RECOLORED, BROKEN }

    private final Backend<A> backend;
    private final Host host;
    private final Map<Object, Target<A>> targets = new HashMap<Object, Target<A>>();
    private final Map<Object, Object> layouts = new HashMap<Object, Object>();
    private final List<Target<A>> recolored = new ArrayList<Target<A>>();
    private final float[] turns = new float[Chroma.TURN_FLOATS];
    private Pass pass = Pass.IDLE;
    private int paints;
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
        // The end of the last frame did not run when its render stopped early, so its colors must not go into the pristine copy.
        restore();
        if (!host.running()) {
            close();
            return;
        }
        long start = DevMode.enabled() ? System.nanoTime() : 0;
        try {
            int now = host.texturePaints();
            boolean changed = texelsStale || now != paints;
            paints = now;
            texelsStale = false;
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
            for (Target<A> target : targets.values()) {
                target.recolor(turns);
                recolored.add(target);
            }
            if (DevMode.enabled()) DevMode.hooks().chromaRecolorEnd();
        } catch (RuntimeException e) {
            stop(e);
        }
        if (DevMode.enabled()) DevMode.hooks().chromaRecolorCpu(System.nanoTime() - start);
    }

    /** Gives the atlases back their painted colors at the end of a frame, after the harness saw the frame. */
    public void frameEnd() {
        host.frameDrawn(pass == Pass.RECOLORED ? seconds : SkyClock.longSeconds());
        long start = DevMode.enabled() ? System.nanoTime() : 0;
        if (DevMode.enabled()) DevMode.hooks().chromaRestoreBegin();
        restore();
        if (DevMode.enabled()) DevMode.hooks().chromaRestoreEnd(System.nanoTime() - start, targets);
    }

    /** Gives the atlases back their painted colors before Albedo or the game writes new sprites into them in the middle of a frame. */
    public void restore() {
        if (recolored.isEmpty()) return;
        to(Pass.IDLE);
        List<Target<A>> done = new ArrayList<Target<A>>(recolored);
        recolored.clear();
        try {
            for (Target<A> target : done) target.restore();
        } catch (RuntimeException e) {
            stop(e);
        }
    }

    private void to(Pass next) {
        if (pass != Pass.BROKEN) pass = next;
    }

    private void drop(Map<Object, ? extends A> live) {
        for (Iterator<Map.Entry<Object, Target<A>>> it = targets.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Object, Target<A>> e = it.next();
            if (live.containsKey(e.getKey())) continue;
            it.remove();
            e.getValue().close();
        }
        layouts.keySet().retainAll(live.keySet());
    }

    private void build(Object id, A atlas) {
        Target<A> old = targets.remove(id);
        try {
            buildTarget(id, atlas, old);
        } finally {
            // The old target closes here unless the atlas keeps it, also when a step throws.
            if (old != null && targets.get(id) != old) old.close();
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
        int[][] levels = texels.levels(size.levels);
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

    private void close() {
        restore();
        for (Target<A> target : targets.values()) target.close();
        targets.clear();
        layouts.clear();
        texelsStale = true;
    }
}

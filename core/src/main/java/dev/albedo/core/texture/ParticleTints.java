package dev.albedo.core.texture;

import dev.albedo.core.Category;
import dev.albedo.core.Policy;
import dev.albedo.core.config.Appearance;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * The color that the game multiplies the texture of a particle with (smoke is almost black, dust has the color of its
 * block), which would darken a recolored texture. The adapter calls {@link #begin} before a particle draws and
 * {@link #end} after the frame, so that the particle has the changed color only while it draws, all on the render thread.
 *
 * @param <S> what a particle draws, such as a sprite, which this class holds weakly
 */
public final class ParticleTints<S> {
    /** A particle whose color the adapter can set. */
    public interface Particle {
        void albedoColor(float r, float g, float b);
    }

    private enum Tint {
        KEEP,
        /** The brightness of the color, so that a gray texture stays gray and as dark as before. */
        GRAY,
        /** White, so that the particle shows the colors of its texture. */
        NONE
    }

    private final Function<? super S, TextureKey> keys;
    private final Predicate<? super S> chroma;
    /** By source, because a name lookup for each particle in each frame is too slow. */
    private final Map<S, Tint> tints = new WeakHashMap<S, Tint>();
    private Policy policy = Policy.DISABLED;
    private boolean gpuHue;
    /** The particle that has a changed color now, or null, its own color, and the gray that it has in place of it. */
    private Particle changed;
    private float red, green, blue, gray;

    /**
     * @param keys gives the {@link #key} of a source
     * @param chroma whether a look with Chroma really paints it in a source: never in a sheet with tiles, always in a copy of
     *     {@link BitAtlases}, and in other sprites only while the GPU pass of Chroma runs
     */
    public ParticleTints(Function<? super S, TextureKey> keys, Predicate<? super S> chroma) {
        this.keys = keys;
        this.chroma = chroma;
    }

    /**
     * The texture whose look a particle takes.
     *
     * @param bits whether the particles draw the items and blocks from a {@link BitAtlases} copy, in the look of the particles
     * @return null when the texture is an item or a block that keeps its look
     */
    public static TextureKey key(String location, boolean bits) {
        TextureKey key = TextureClassifier.classify(location);
        return key.category() == Category.PARTICLES ? key : bits ? new TextureKey(Category.PARTICLES, key.id()) : null;
    }

    /** The texture of each cell of a particle sheet, row by row. */
    public static TextureKey[] cells(String sheet) {
        return Layout.of(sheet).cells();
    }

    /** Gives a particle that draws next its color for the look of its source, and the one before it its own color again. */
    public void begin(Policy now, Particle particle, S source, float r, float g, float b) {
        if (particle == changed) {
            // Drawn again with no other particle between: the color is the one from here, or a new one that the particle just set.
            if (r == gray && g == gray && b == gray) {
                r = red;
                g = green;
                b = blue;
            } else {
                changed = null;
            }
        }
        end();
        if (now != policy) {
            tints.clear();
            policy = now;
        }
        Tint tint = tints.get(source);
        if (tint == null) {
            TextureKey key = keys.apply(source);
            tint = key == null ? Tint.KEEP : of(now.appearanceFor(key), chroma.test(source));
            tints.put(source, tint);
        }
        if (tint == Tint.KEEP) return;
        changed = particle;
        red = r;
        green = g;
        blue = b;
        gray = tint == Tint.NONE ? 1 : PixelTransformer.luma(r, g, b);
        particle.albedoColor(gray, gray, gray);
    }

    /** Gives the last particle its own color again. */
    public void end() {
        if (changed != null) changed.albedoColor(red, green, blue);
        changed = null;
    }

    /** Looks up each source again when the GPU pass of Chroma starts or stops, which the adapter tells before each frame. */
    public void gpuHue(boolean now) {
        if (now != gpuHue) clear();
        gpuHue = now;
    }

    /** Looks up each source again, because the {@link #key} of some changed. */
    public void clear() {
        tints.clear();
    }

    private static Tint of(Appearance a, boolean chroma) {
        // A picked color shows as it is, and Chroma colors are picked too.
        if (chroma && a.changesPixels() && a.chroma().isOn() && !a.chroma().edge()) return Tint.NONE;
        switch (a.mode()) {
            case SOLID:
            case RECOLOR: return Tint.NONE;
            case GRAYSCALE: return Tint.GRAY;
            default: return Tint.KEEP; // the average color of smoke is as dark as the smoke
        }
    }
}

package dev.albedo.core.texture;

import dev.albedo.core.Category;
import dev.albedo.core.Policy;
import dev.albedo.core.config.Appearance;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;
import java.util.function.Predicate;

public final class ParticleTints<S> {
    public interface Particle {
        void albedoColor(float r, float g, float b);
    }

    private enum Tint {
        KEEP,
        GRAY,
        NONE
    }

    private final Function<? super S, TextureKey> keys;
    private final Predicate<? super S> chroma;
    private final Map<S, Tint> tints = new WeakHashMap<S, Tint>();
    private Policy policy = Policy.DISABLED;
    private boolean gpuHue;
    private Particle changed;
    private float red, green, blue, gray;

    public ParticleTints(Function<? super S, TextureKey> keys, Predicate<? super S> chroma) {
        this.keys = keys;
        this.chroma = chroma;
    }

    public static TextureKey key(String location, boolean bits) {
        TextureKey key = TextureClassifier.classify(location);
        return key.category() == Category.PARTICLES ? key : bits ? new TextureKey(Category.PARTICLES, key.id()) : null;
    }

    public static TextureKey[] cells(String sheet) {
        return Layout.of(sheet).cells();
    }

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

    public void end() {
        if (changed != null) changed.albedoColor(red, green, blue);
        changed = null;
    }

    public void gpuHue(boolean now) {
        if (now != gpuHue) clear();
        gpuHue = now;
    }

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

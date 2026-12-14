package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.Colors;
import dev.albedo.core.PixelBuffer;
import dev.albedo.core.Policy;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.CategorySettings;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.SkyDesign;
import dev.albedo.core.config.SkyLayer;
import dev.albedo.core.sky.SkyBaker;
import dev.albedo.core.sky.SkyImage;
import dev.albedo.core.sky.SkyMeteors;
import dev.albedo.core.sky.SkyTurn;
import dev.albedo.core.texture.Thumbnails;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

/**
 * The whole sky around the player from north to north, baked from the same layers as that of the game, with as many pixels for a degree
 * in both directions. It begins a little below the horizon and ends where the picture does.
 */
final class Skyline {
    private static final float BELOW = -15, FULL_TURN = 360;
    /** The colors of the sky of the game at noon, high up and at the horizon. */
    private static final int DAY = 0xFF78A7FF, HORIZON = 0xFFC0D8FF;
    private static final float DAY_FROM = 60;
    /** How long the shutter is open for the meteors, which a still picture has no other way to show. */
    private static final int EXPOSURE_S = 30;
    static final int MOST_BYTES = 30_000_000;
    /** The sun and the moon of the game are 30 wide and 20 wide at a distance of 100. */
    private static final float SUN = 33, MOON = 23, SUN_HEIGHT = 40, SUN_SIDE = 270, MOON_SIDE = 90;

    private final Thumbnails textures;
    /** The sky of the last picture, and the ones that the player can choose next. */
    private volatile SkyImage baked;
    private final Map<SkyDesign, SkyImage> prepared = new ConcurrentHashMap<SkyDesign, SkyImage>();

    Skyline(Thumbnails textures) {
        this.textures = textures;
    }

    /** The highest direction of a picture, in degrees. */
    static float top(int w, int h) { return Math.min(SkyImage.TOP, BELOW + FULL_TURN * h / w); }

    /** Null as soon as nobody wants the picture any more. */
    PixelBuffer.Heap paint(Profile p, int w, int h, BooleanSupplier stale) {
        CategorySettings cs = p.get(Category.SKY);
        PixelBuffer.Heap out = new PixelBuffer.Heap(w, h);
        if (cs.style() == Appearance.Mode.LAYERS) {
            SkyImage img = baked(cs.sky(), w, stale, () -> true);
            if (img == null) return null;
            layers(img, out);
        } else {
            for (int y = 0; y < h; y++) Arrays.fill(out.argb(), y * w, (y + 1) * w, plain(cs, height(out, y)));
        }
        Policy policy = Policy.of(p);
        PixelBuffer.Heap sun = first(policy, "minecraft:sun", "minecraft:celestial/sun");
        PixelBuffer.Heap moon = first(policy, "minecraft:moon_phases", "minecraft:celestial/moon/full_moon");
        if (sun != null) light(sun, sun.width(), sun.height(), out, SUN_SIDE, SUN);
        if (moon != null) {
            boolean phases = moon.width() == 2 * moon.height();
            light(moon, phases ? moon.width() / 4 : moon.width(), phases ? moon.height() / 2 : moon.height(), out, MOON_SIDE, MOON);
        }
        return out;
    }

    /**
     * Bakes the skies that later pictures can show, as many as have room, and forgets all others.
     *
     * @param stale whether nobody wants this sky ahead any more, which ends all of it with null
     * @param hurry whether a picture waits for this sky now
     */
    Boolean prepare(List<SkyDesign> designs, int width, Predicate<SkyDesign> stale, Predicate<SkyDesign> hurry) {
        Set<SkyDesign> wanted = new LinkedHashSet<SkyDesign>();
        for (SkyDesign d : designs) wanted.add(d.baked());
        prepared.keySet().retainAll(wanted);
        int bytes = 0;
        for (SkyDesign d : wanted) {
            if (stale.test(d)) return null;
            SkyImage img = baked(d, width, () -> stale.test(d), () -> hurry.test(d));
            if (img == null) return null;
            bytes += img.bytes();
            if (bytes > MOST_BYTES) {
                prepared.remove(d);
                return true;
            }
            prepared.put(d, img);
        }
        return true;
    }

    void forgetPrepared() { prepared.clear(); }

    /** The direction of a row in degrees. */
    private static float height(PixelBuffer.Heap out, int y) { return top(out.width(), out.height()) - (y + 0.5f) * FULL_TURN / out.width(); }

    private SkyImage ready(SkyDesign design, int width) {
        SkyDesign key = design.baked();
        SkyImage last = baked, ahead = prepared.get(key);
        if (ahead != null && ahead.width() == width) return ahead.withDesign(design);
        return last != null && last.width() == width && last.design().baked().equals(key) ? last.withDesign(design) : null;
    }

    /** A sky that is ready never waits for the bake of another one. */
    private SkyImage baked(SkyDesign design, int width, BooleanSupplier stale, BooleanSupplier hurry) {
        SkyImage ready = ready(design, width);
        return ready != null ? ready : bake(design, width, stale, hurry);
    }

    /** One at a time, so that a picture waits for the bake that was prepared for it and does not start the same one again. */
    private synchronized SkyImage bake(SkyDesign design, int width, BooleanSupplier stale, BooleanSupplier hurry) {
        SkyImage ready = ready(design, width);
        if (ready != null) return ready;
        SkyImage img = SkyBaker.bakeAhead(design, width, Math.max(1, width / 2), stale, hurry);
        if (img == null) return null;
        List<SkyLayer> layers = design.layers();
        for (int i = 0; i < layers.size(); i++) {
            SkyLayer l = layers.get(i);
            if (l.kind() == SkyLayer.Kind.METEORS && l.output() == SkyLayer.Output.SHOW) SkyMeteors.expose(img, i, EXPOSURE_S, img.argb());
        }
        return baked = img;
    }

    private static void layers(SkyImage img, PixelBuffer.Heap out) {
        int w = out.width(), above = Math.round((SkyImage.TOP - top(w, out.height())) * w / FULL_TURN);
        int rows = Math.min(img.height(), above + out.height());
        SkyDesign design = img.design();
        boolean turns = design.turning().turns(), ends = design.drawnExtent() == SkyDesign.Extent.HORIZON;
        int[] argb = turns ? SkyTurn.preview(design.turning()).resample(img, rows, w, rows) : img.argb(), px = out.argb();
        int[] ground = new int[w];
        for (int x = 0; x < w && ends; x++) {
            float[] rgb = img.fogRgb(SkyTurn.STILL, (x + 0.5f) * FULL_TURN / w - 180, 1);
            ground[x] = Colors.argb(255, Math.round(rgb[0] * 255), Math.round(rgb[1] * 255), Math.round(rgb[2] * 255));
        }
        for (int y = 0; y < out.height(); y++) {
            if (ends && height(out, y) < 0) {
                System.arraycopy(ground, 0, px, y * w, w);
                continue;
            }
            int from = Math.min(rows - 1, above + y) * w;
            for (int x = 0; x < w; x++) px[y * w + x] = argb[from + x] | 0xFF000000;
        }
    }

    private static int plain(CategorySettings cs, float height) {
        if (cs.style() == Appearance.Mode.SOLID) return cs.appearance().color() | 0xFF000000;
        float part = Math.max(0, Math.min(1, height / DAY_FROM));
        return Colors.argb(255, mix(Colors.red(HORIZON), Colors.red(DAY), part), mix(Colors.green(HORIZON), Colors.green(DAY), part),
                mix(Colors.blue(HORIZON), Colors.blue(DAY), part));
    }

    private static int mix(int a, int b, float part) { return Math.round(a + (b - a) * part); }

    private PixelBuffer.Heap first(Policy policy, String... ids) {
        for (String id : ids) {
            PixelBuffer.Heap img = textures.texture(policy, Category.SKY, id);
            if (img != null) return img;
        }
        return null;
    }

    /** Adds the light of the sun or the moon to the sky, as the game does. */
    private static void light(PixelBuffer.Heap img, int iw, int ih, PixelBuffer.Heap out, float side, float degrees) {
        float scale = out.width() / FULL_TURN;
        int size = Math.max(1, Math.round(degrees * scale));
        // Whole steps of real pixels, as in all pictures of textures.
        if (size >= iw) size = Math.round((float) size / iw) * iw;
        int x0 = Math.round(side * scale - size / 2f);
        int y0 = Math.round((top(out.width(), out.height()) - SUN_HEIGHT) * scale - size / 2f);
        for (int y = Math.max(0, y0); y < Math.min(out.height(), y0 + size); y++) {
            for (int x = Math.max(0, x0); x < Math.min(out.width(), x0 + size); x++) {
                int s = img.getArgb((x - x0) * iw / size, (y - y0) * ih / size), d = out.getArgb(x, y), a = Colors.alpha(s);
                out.setArgb(x, y, Colors.argb(255, Colors.red(d) + Colors.red(s) * a / 255, Colors.green(d) + Colors.green(s) * a / 255,
                        Colors.blue(d) + Colors.blue(s) * a / 255));
            }
        }
    }
}

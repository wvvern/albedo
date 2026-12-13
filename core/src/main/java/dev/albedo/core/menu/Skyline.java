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
import dev.albedo.core.sky.SkyPresets;
import dev.albedo.core.sky.SkyTurn;
import dev.albedo.core.texture.Thumbnails;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/** The skies of the pictures, baked from the same layers as those of the game. All but {@link #card} is for the thread of the pictures. */
final class Skyline {
    private static final int BAKE_W = 512, BAKE_H = 256, CARD_W = 256, CARD_H = 128, AVERAGE_W = 128, AVERAGE_H = 64;
    /** The directions of a picture with a ground: 110 degrees around the sunset, from just under the horizon to high up. */
    private static final float FACING = 270, VIEW = 110, HIGH = 62, LOW = -4;
    /** The colors of the sky of the game at noon, high up and at the horizon. */
    private static final int DAY = 0xFF78A7FF, HORIZON = 0xFFC0D8FF;
    /** How long the shutter is open for the meteors, which a still picture has no other way to show. */
    private static final int EXPOSURE_S = 30;
    /** The sun and the moon of the game are 30 wide and 20 wide at a distance of 100. */
    private static final float SUN = 33, MOON = 23, CELESTIAL_HEIGHT = 40;
    private static final int CARDS = 48;

    private SkyImage baked;
    private SkyDesign averageOf;
    private PixelBuffer.Heap average;
    /** {@link #MAKING} for one that is not ready. */
    private final Map<SkyDesign, PixelBuffer.Heap> cards = new LinkedHashMap<SkyDesign, PixelBuffer.Heap>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<SkyDesign, PixelBuffer.Heap> eldest) { return size() > CARDS; }
    };
    private static final PixelBuffer.Heap MAKING = new PixelBuffer.Heap(0, 0);

    private SkyImage baked(SkyDesign design) {
        SkyImage last = baked;
        if (last != null && last.design().baked().equals(design.baked())) return last.withDesign(design);
        return baked = SkyBaker.bake(design, BAKE_W, BAKE_H, () -> false);
    }

    /** The sky behind a small world. */
    PixelBuffer.Heap behind(Profile p, int w, int h) {
        CategorySettings cs = p.get(Category.SKY);
        PixelBuffer.Heap out = new PixelBuffer.Heap(w, h);
        SkyImage img = cs.style() == Appearance.Mode.LAYERS ? baked(cs.sky()) : null;
        for (int y = 0; y < h; y++) {
            float up = HIGH - (HIGH - LOW) * (y + 0.5f) / h;
            for (int x = 0; x < w; x++) {
                out.setArgb(x, y, img == null ? plain(cs, up) : at(img, FACING - VIEW / 2 + VIEW * x / w, up));
            }
        }
        return out;
    }

    private static int plain(CategorySettings cs, float up) {
        if (cs.style() == Appearance.Mode.SOLID) return cs.appearance().color() | 0xFF000000;
        float part = Math.max(0, Math.min(1, up / 60));
        return mix(HORIZON, DAY, part);
    }

    private static int mix(int a, int b, float part) {
        return Colors.argb(255, Math.round(Colors.red(a) + (Colors.red(b) - Colors.red(a)) * part),
                Math.round(Colors.green(a) + (Colors.green(b) - Colors.green(a)) * part),
                Math.round(Colors.blue(a) + (Colors.blue(b) - Colors.blue(a)) * part));
    }

    private static int at(SkyImage img, float azimuth, float up) {
        int x = Math.floorMod((int) (azimuth / 360 * img.width()), img.width());
        int y = Math.min(img.height() - 1, (int) ((SkyImage.TOP - up) / (SkyImage.TOP - SkyImage.BOTTOM) * img.height()));
        return img.argb()[y * img.width() + x] | 0xFF000000;
    }

    /** The lowest direction that {@link #around} shows of a sky. */
    static float bottom(CategorySettings sky) {
        return sky.style() == Appearance.Mode.LAYERS ? SkyImage.layersBottom(sky.sky().drawnExtent()) : 0;
    }

    /** One pixel with the average color of a sky down to the horizon. Its small bake leaves the time of a drag to the large picture. */
    PixelBuffer.Heap average(SkyDesign design) {
        if (design.equals(averageOf)) return average;
        SkyImage img = SkyBaker.bake(design, AVERAGE_W, AVERAGE_H, () -> false);
        float part = (SkyImage.TOP - SkyImage.layersBottom(SkyDesign.Extent.HORIZON)) / (SkyImage.TOP - SkyImage.BOTTOM);
        int n = Math.max(1, Math.round(part * AVERAGE_H)) * AVERAGE_W;
        long red = 0, green = 0, blue = 0;
        for (int i = 0; i < n; i++) {
            int argb = img.argb()[i];
            red += Colors.red(argb);
            green += Colors.green(argb);
            blue += Colors.blue(argb);
        }
        averageOf = design;
        return average = new PixelBuffer.Heap(1, 1, new int[]{Colors.argb(255, (int) (red / n), (int) (green / n), (int) (blue / n))});
    }

    PixelBuffer.Heap around(Thumbnails textures, Profile p, int w, int h) {
        CategorySettings cs = p.get(Category.SKY);
        float bottom = bottom(cs);
        PixelBuffer.Heap out = new PixelBuffer.Heap(w, h);
        if (cs.style() == Appearance.Mode.LAYERS) {
            SkyImage img = baked(cs.sky());
            int rows = Math.max(1, Math.min(BAKE_H, Math.round((SkyImage.TOP - bottom) / (SkyImage.TOP - SkyImage.BOTTOM) * BAKE_H)));
            int[] argb = cs.sky().turning().turns() ? SkyTurn.preview(cs.sky().turning()).resample(img, rows, BAKE_W, rows) : img.argb();
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) out.setArgb(x, y, argb[y * rows / h * BAKE_W + x * BAKE_W / w] | 0xFF000000);
            }
        } else {
            for (int y = 0; y < h; y++) {
                int argb = plain(cs, SkyImage.TOP - (SkyImage.TOP - bottom) * (y + 0.5f) / h);
                for (int x = 0; x < w; x++) out.setArgb(x, y, argb);
            }
        }
        Policy policy = Policy.of(p);
        PixelBuffer.Heap sun = first(textures, policy, "minecraft:sun", "minecraft:celestial/sun");
        PixelBuffer.Heap moon = first(textures, policy, "minecraft:moon_phases", "minecraft:celestial/moon/full_moon");
        if (sun != null) light(sun, sun.width(), sun.height(), out, bottom, FACING, SUN);
        if (moon != null) {
            boolean phases = moon.width() == 2 * moon.height();
            light(moon, phases ? moon.width() / 4 : moon.width(), phases ? moon.height() / 2 : moon.height(), out, bottom, 360 - FACING, MOON);
        }
        return out;
    }

    private static PixelBuffer.Heap first(Thumbnails textures, Policy policy, String... ids) {
        for (String id : ids) {
            PixelBuffer.Heap img = textures.texture(policy, Category.SKY, id);
            if (img != null) return img;
        }
        return null;
    }

    /** Adds the light of the sun or the moon to the sky, as the game does. */
    private static void light(PixelBuffer.Heap img, int iw, int ih, PixelBuffer.Heap out, float bottom, float azimuth, float size) {
        float perX = 360f / out.width(), perY = (SkyImage.TOP - bottom) / out.height();
        int x0 = Math.round((azimuth - size / 2) / perX), y0 = Math.round((SkyImage.TOP - CELESTIAL_HEIGHT - size / 2) / perY);
        int w = Math.max(1, Math.round(size / perX)), h = Math.max(1, Math.round(size / perY));
        for (int y = Math.max(0, y0); y < Math.min(out.height(), y0 + h); y++) {
            for (int x = Math.max(0, x0); x < Math.min(out.width(), x0 + w); x++) {
                int s = img.getArgb((x - x0) * iw / w, (y - y0) * ih / h), d = out.getArgb(x, y), a = Colors.alpha(s);
                out.setArgb(x, y, Colors.argb(255, Math.min(255, Colors.red(d) + Colors.red(s) * a / 255),
                        Math.min(255, Colors.green(d) + Colors.green(s) * a / 255), Math.min(255, Colors.blue(d) + Colors.blue(s) * a / 255)));
            }
        }
    }

    /** For the client thread. */
    PixelBuffer.Heap card(SkyDesign design, Executor worker, Consumer<Throwable> errors) {
        synchronized (cards) {
            PixelBuffer.Heap done = cards.get(design);
            if (done != null) return done == MAKING ? null : done;
            cards.put(design, MAKING);
        }
        worker.execute(() -> {
            synchronized (cards) {
                if (cards.get(design) != MAKING) return;
            }
            try {
                PixelBuffer.Heap made = card(design);
                synchronized (cards) {
                    cards.put(design, made);
                }
            } catch (RuntimeException | OutOfMemoryError e) {
                errors.accept(e);
            }
        });
        return null;
    }

    private static PixelBuffer.Heap card(SkyDesign design) {
        SkyImage img = SkyBaker.bake(design, CARD_W, CARD_H, () -> false);
        float bottom = SkyImage.layersBottom(SkyDesign.Extent.HORIZON);
        int rows = Math.max(1, Math.round((SkyImage.TOP - bottom) / (SkyImage.TOP - SkyImage.BOTTOM) * CARD_H));
        int[] src = Arrays.copyOf(img.argb(), rows * CARD_W), out = new int[rows * CARD_W];
        List<SkyLayer> layers = design.layers();
        for (int i = 0; i < layers.size(); i++) {
            SkyLayer l = layers.get(i);
            if (l.kind() == SkyLayer.Kind.METEORS && l.output() == SkyLayer.Output.SHOW) SkyMeteors.expose(img, i, EXPOSURE_S, src);
        }
        // North is at the left edge of the bake, and what the sky is about goes to the middle of the card.
        int shift = Math.floorMod(Math.round(facing(design) / 360f * CARD_W) - CARD_W / 2, CARD_W);
        for (int i = 0; i < out.length; i++) out[i] = src[i - i % CARD_W + (i % CARD_W + shift) % CARD_W] | 0xFF000000;
        return new PixelBuffer.Heap(CARD_W, rows, out);
    }

    private static float facing(SkyDesign design) {
        for (SkyPresets.Preset p : SkyPresets.all()) if (p.design().layers().equals(design.layers())) return p.facing();
        return FACING;
    }
}

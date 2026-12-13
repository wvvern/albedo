package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.PixelBuffer;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.CategorySettings;
import dev.albedo.core.config.Profile;
import dev.albedo.core.sky.SkyClock;
import dev.albedo.core.texture.Thumbnails;
import dev.albedo.settingsui.api.Block;
import dev.albedo.settingsui.api.Canvas;
import dev.albedo.settingsui.api.Drawing;
import dev.albedo.settingsui.api.Image;

import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** The sky of the profile with its clouds. It is painted again only when the sky changes, or turned by a pixel. */
final class SkyView implements Drawing {
    /** A wider picture shows with half of its pixels while a slider moves or the sky turns fast, because a whole one takes too long. */
    private static final int QUICK_WIDTH = 800;
    private static final double SECOND_STEPS = 10, FAST_STEPS = 3, DAY_SECONDS = 1200;
    private static final int CLOUDS = 7, CLOUD = 0xBFFFFFFF, FAINT_CLOUD = 0x38FFFFFF;

    private static final class Key {
        final Profile profile;
        final int w, h, stamp;
        final long step;

        Key(Profile profile, int w, int h, int stamp, long step) {
            this.profile = profile;
            this.w = w;
            this.h = h;
            this.stamp = stamp;
            this.step = step;
        }

        /** Whether only the turn of the sky can differ. */
        boolean sameSky(Key k) {
            return k != null && k.w == w && k.h == h && k.stamp == stamp
                    && (k.profile == profile || k.profile.get(Category.SKY).equals(profile.get(Category.SKY)));
        }

        @Override public boolean equals(Object o) { return o instanceof Key && ((Key) o).step == step && sameSky((Key) o); }

        @Override public int hashCode() { return w * 31 + h; }
    }

    private final Supplier<Profile> now;
    private final Thumbnails textures;
    private final Picture<Key, PixelBuffer.Heap> quick, sharp;
    private PixelBuffer.Heap shown;
    private Image image;

    SkyView(Supplier<Profile> now, Thumbnails textures, Executor worker, Consumer<Throwable> errors) {
        this.now = now;
        this.textures = textures;
        Skyline small = new Skyline(textures), large = new Skyline(textures);
        quick = new Picture<Key, PixelBuffer.Heap>(worker, errors, (key, newest) -> small.paint(key.profile, key.w, key.h, () -> false));
        sharp = new Picture<Key, PixelBuffer.Heap>(worker, errors, (key, newest) -> large.paint(key.profile, key.w, key.h,
                () -> !key.sameSky(newest.get())));
    }

    Block block() { return turns() ? Block.moving(Block.Size.HIGH, this) : Block.preview(Block.Size.HIGH, this); }

    private boolean turns() {
        CategorySettings sky = now.get().get(Category.SKY);
        return sky.style() == Appearance.Mode.LAYERS && sky.sky().turning().turns();
    }

    @Override
    public void draw(Canvas canvas, int width, int height) {
        Profile p = now.get();
        long step = 0;
        boolean fast = false;
        if (turns()) {
            double perSecond = Math.min(SECOND_STEPS, p.get(Category.SKY).sky().turning().turnsPerDay() / DAY_SECONDS * width);
            fast = perSecond > FAST_STEPS;
            step = (long) (SkyClock.longSeconds() * perSecond);
        }
        PixelBuffer.Heap sky = picture(p, width, height, step, fast);
        if (sky == null) return;
        if (sky != shown) {
            shown = sky;
            image = new Image(sky.width(), sky.height(), sky.argb());
        }
        canvas.image(image, 0, 0, width, height);
        if (p.get(Category.CLOUDS).style() != Appearance.Mode.HIDDEN) clouds(canvas, p, width, height);
    }

    private PixelBuffer.Heap picture(Profile p, int w, int h, long step, boolean fast) {
        int stamp = textures.stamp();
        Key key = new Key(p, w, h, stamp, step), half = new Key(p, (w + 1) / 2, (h + 1) / 2, stamp, step);
        if (fast && w > QUICK_WIDTH) return quick.of(half);
        if (w <= QUICK_WIDTH || key.sameSky(sharp.lastKey())) return sharp.of(key);
        PixelBuffer.Heap before = quick.of(half), after = sharp.of(key);
        return before == null ? after : before;
    }

    private static void clouds(Canvas c, Profile p, int width, int height) {
        float unit = c.scale();
        int argb = p.get(Category.SKY).style() == Appearance.Mode.ORIGINAL ? CLOUD : FAINT_CLOUD;
        for (int i = 0; i < CLOUDS; i++) {
            float x = (i * 263 % (width / unit + 200) - 130) * unit, y = height * (0.2f + 0.09f * (i * 5 % 4));
            cloud(c, x, y, 60 + i * 17 % 50, 7, argb);
            cloud(c, x + 22 * unit, y + 7 * unit, 50 + i * 29 % 60, 6, argb);
        }
    }

    private static void cloud(Canvas c, float x, float y, int w, int h, int argb) {
        c.fill(Math.round(x), Math.round(y), Math.round(w * c.scale()), Math.round(h * c.scale()), argb);
    }
}

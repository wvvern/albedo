package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.PixelBuffer;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.CategorySettings;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.SkyDesign;
import dev.albedo.core.sky.SkyClock;
import dev.albedo.core.texture.Thumbnails;
import dev.albedo.settingsui.api.Block;
import dev.albedo.settingsui.api.Canvas;
import dev.albedo.settingsui.api.Drawing;
import dev.albedo.settingsui.api.Image;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** The sky of the profile with its clouds. It is painted again only when the sky changes, or turned by a pixel. */
final class SkyView implements Drawing {
    /** A wider picture shows with half of its pixels while a slider moves or the sky turns fast, because a whole one takes too long. */
    private static final int QUICK_WIDTH = 800;
    private static final double SECOND_STEPS = 10, FAST_STEPS = 3, DAY_SECONDS = 1200;
    /** The menu asks for the block of an open page several times in this time. */
    static volatile int unseenMs = 1500;
    private static final int CLOUDS = 7, MOST_PREPARED = 12, CLOUD = 0xBFFFFFFF, FAINT_CLOUD = 0x38FFFFFF;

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
    /** The bakes of the skies that the player can choose, so that each is there at once. */
    private final Picture<Key, Boolean> others;
    private final Skyline small;
    private final Executor later;
    /** The width of the pictures of the quick thread. */
    private volatile int smallWidth;
    /** The sky of the last picture, for the other threads: only the client thread may ask for the settings, or Undo can lose its steps. */
    private volatile CategorySettings asked;
    private volatile long seen;
    /** Only for the thread that prepares. */
    private boolean isWatched;
    private PixelBuffer.Heap shown;
    private Image image;
    private int width, height;

    /**
     * @param quickly the thread of the pictures that the menu may wait for
     * @param ahead the thread that only prepares skies, so that nothing else waits for them
     * @param later the same thread, about a second later
     */
    SkyView(Supplier<Profile> now, Thumbnails textures, Executor quickly, Executor worker, Executor ahead, Executor later,
            Consumer<Throwable> errors) {
        this.now = now;
        this.textures = textures;
        this.later = later;
        small = new Skyline(textures);
        Skyline large = new Skyline(textures);
        quick = new Picture<Key, PixelBuffer.Heap>(quickly, errors, (key, newest) -> small.paint(key.profile, key.w, key.h, () -> false));
        others = new Picture<Key, Boolean>(ahead, errors, this::prepare);
        sharp = new Picture<Key, PixelBuffer.Heap>(worker, errors, (key, newest) -> large.paint(key.profile, key.w, key.h,
                () -> !key.sameSky(newest.get())));
    }

    /** The picture is asked for with the page, because the page already has to know whether it changes in the next frames. */
    Block block() {
        seen = System.nanoTime();
        return turns() || width == 0 || !isDone(now.get()) ? Block.moving(Block.Size.HIGH, this) : Block.preview(Block.Size.HIGH, this);
    }

    private boolean isDone(Profile p) {
        picture(p, width, height, 0, false);
        return key(p, width, height, 0).sameSky((width > QUICK_WIDTH ? sharp : quick).lastKey());
    }

    /** The custom skies that can show next, with the one of the style first. */
    private static List<SkyDesign> choices(Profile p) {
        List<SkyDesign> out = new ArrayList<SkyDesign>();
        out.add(Skies.withLayers(p).get(Category.SKY).sky());
        for (Skies.Choice c : Skies.of(p)) if (c.design() != null) out.add(Skies.choose(p, c).get(Category.SKY).sky());
        return out.subList(0, Math.min(MOST_PREPARED, out.size()));
    }

    private Boolean prepare(Key key, Supplier<Key> newest) {
        if (!isWatched) {
            isWatched = true;
            later.execute(this::freeUnseen);
        }
        Boolean done = small.prepare(choices(key.profile), key.w,
                sky -> key.w != smallWidth || !isSeen() || isOther(key.profile) && !shows(sky),
                sky -> isOther(key.profile) && shows(sky));
        if (done == null) others.forget(); // so that it begins again when the page comes back, or this sky
        return done;
    }

    /** Frees the prepared skies after the page closed, which the menu does not tell. On the thread that prepares. */
    private void freeUnseen() {
        if (isSeen()) {
            later.execute(this::freeUnseen);
            return;
        }
        isWatched = false;
        others.forget();
        small.forgetPrepared();
    }

    private boolean isSeen() { return (System.nanoTime() - seen) / 1_000_000 < unseenMs; }

    private boolean isOther(Profile before) { return !asked.equals(before.get(Category.SKY)); }

    private boolean shows(SkyDesign baked) {
        CategorySettings sky = asked;
        return sky.style() == Appearance.Mode.LAYERS && sky.sky().baked().equals(baked);
    }

    private boolean turns() {
        CategorySettings sky = now.get().get(Category.SKY);
        return sky.style() == Appearance.Mode.LAYERS && sky.sky().turning().turns();
    }

    @Override
    public void draw(Canvas canvas, int width, int height) {
        this.width = width;
        this.height = height;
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

    private Key key(Profile p, int w, int h, long step) { return new Key(p, w, h, textures.stamp(), step); }

    private PixelBuffer.Heap picture(Profile p, int w, int h, long step, boolean fast) {
        boolean wide = w > QUICK_WIDTH;
        Key key = key(p, w, h, step), half = wide ? key(p, (w + 1) / 2, (h + 1) / 2, step) : key;
        smallWidth = half.w;
        asked = p.get(Category.SKY);
        if (wide && !fast && key.sameSky(sharp.lastKey())) {
            others.of(key(p, half.w, half.h, 0));
            return sharp.of(key);
        }
        PixelBuffer.Heap before = half.sameSky(quick.lastKey()) ? quick.of(half) : quick.soon(half);
        if (!wide || fast) {
            if (half.sameSky(quick.lastKey())) others.of(key(p, half.w, half.h, 0));
            return before;
        }
        PixelBuffer.Heap after = sharp.of(key);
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

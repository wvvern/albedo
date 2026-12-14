package dev.albedo.core.menu;

import dev.albedo.core.PixelBuffer;
import dev.albedo.core.config.Chroma;
import dev.albedo.core.config.Profile;
import dev.albedo.core.sky.SkyClock;
import dev.albedo.core.texture.Thumbnail;
import dev.albedo.settingsui.api.Block;
import dev.albedo.settingsui.api.Canvas;
import dev.albedo.settingsui.api.Drawing;
import dev.albedo.settingsui.api.Image;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/** Textures side by side in their look. They are painted again only when a setting, the textures or the hue of a rainbow changes. */
final class TextureView implements Drawing {
    /** How many pictures the rainbow has in one turn and, for a fast one, at most in a second. */
    private static final double TURN_STEPS = 256, SECOND_STEPS = 20;
    /** How many textures are painted before it is known how many have room. */
    private static final int FIRST = 40;

    private static final class Key {
        final Profile profile;
        final int stamp;
        /** How many textures have room, because the others need no paint for a rainbow. */
        final int shown;
        final double seconds;

        Key(Profile profile, int stamp, int shown, double seconds) {
            this.profile = profile;
            this.stamp = stamp;
            this.shown = shown;
            this.seconds = seconds;
        }

        boolean sameLook(Key k) { return k != null && k.stamp == stamp && (k.profile == profile || k.profile.equals(profile)); }

        @Override
        public boolean equals(Object o) { return o instanceof Key && ((Key) o).seconds == seconds && ((Key) o).shown == shown && sameLook((Key) o); }

        @Override public int hashCode() { return stamp; }
    }

    private static final class Painted {
        final List<PixelBuffer.Heap> textures = new ArrayList<PixelBuffer.Heap>();
        int count, speed, height = 16;
    }

    private final Supplier<Profile> now;
    private final IntSupplier stamp;
    private final Function<Profile, List<Thumbnail>> textures;
    private final Picture<Key, Painted> picture;
    /** Only for the thread of the pictures. */
    private Key lookOf;
    private List<Thumbnail> look = Collections.emptyList();
    private Painted shown;
    private Image image;
    private float scale;

    /**
     * @param stamp a number that changes with the textures of the game
     * @param textures the pictures in a profile, for the thread of the pictures
     */
    TextureView(Supplier<Profile> now, IntSupplier stamp, Function<Profile, List<Thumbnail>> textures, Executor worker, Consumer<Throwable> errors) {
        this.now = now;
        this.stamp = stamp;
        this.textures = textures;
        picture = new Picture<Key, Painted>(worker, errors, this::paint);
    }

    /** The picture is asked for with the page, because the page already has to know whether it moves. */
    Block block() {
        if (shown != null) painted(image.width, image.height, scale);
        Painted last = picture.last();
        return last == null || last.speed > 0 || !isCurrent() ? Block.moving(Block.Size.NORMAL, this) : Block.preview(Block.Size.NORMAL, this);
    }

    private boolean isCurrent() { return new Key(now.get(), stamp.getAsInt(), 0, 0).sameLook(picture.lastKey()); }

    /** Whether the last picture has all that the key wants, apart from the moment of a rainbow. */
    private boolean has(Key key) {
        Painted last = picture.last();
        return key.sameLook(picture.lastKey()) && last.textures.size() >= Math.min(key.shown, last.count);
    }

    /** Another look is there at once when it can be, but the next colors of a rainbow come when they are ready. */
    private Painted painted(int width, int height, float scale) {
        Key key = key(width, height, scale);
        if (has(key)) return picture.of(key);
        picture.soon(key);
        // How many have room is known only now, as after a look that hid all of them.
        key = key(width, height, scale);
        return has(key) ? picture.last() : picture.soon(key);
    }

    private Key key(int width, int height, float scale) {
        Painted last = picture.last();
        double seconds = 0;
        if (last != null && last.speed > 0) {
            double step = Math.max(1 / SECOND_STEPS, Chroma.periodMs(last.speed) / 1000 / TURN_STEPS);
            seconds = Math.floor(SkyClock.longSeconds() / step) * step;
        }
        return new Key(now.get(), stamp.getAsInt(), last == null ? FIRST : grid(last, width, height, scale).shown, seconds);
    }

    private static Grid grid(Painted p, int width, int height, float scale) { return new Grid(p.count, p.height, width, height, scale); }

    private Painted paint(Key key, Supplier<Key> newest) {
        if (!key.sameLook(lookOf)) {
            look = textures.apply(key.profile);
            lookOf = key;
        }
        float[] turns = new float[Chroma.MAX_SPEED + 1];
        Chroma.turns(key.seconds, turns);
        Painted out = new Painted();
        out.count = look.size();
        for (Thumbnail t : look) {
            if (out.textures.size() < key.shown) out.textures.add(t.at(turns));
            out.speed = Math.max(out.speed, t.speed());
            out.height = Math.max(out.height, t.height());
        }
        return out;
    }

    @Override
    public void draw(Canvas canvas, int width, int height) {
        scale = canvas.scale();
        Painted p = painted(width, height, scale);
        if (p == null || p.textures.isEmpty()) return;
        if (p != shown || image.width != width || image.height != height) {
            shown = p;
            image = image(p, width, height, scale);
        }
        canvas.image(image, 0, 0, width, height);
    }

    /** One picture with all of them, because the menu keeps each small one that it ever got until it closes, and a rainbow makes many. */
    private static Image image(Painted p, int width, int height, float scale) {
        Grid grid = grid(p, width, height, scale);
        int[] out = new int[width * height];
        for (int i = 0; i < Math.min(grid.shown, p.textures.size()); i++) {
            PixelBuffer.Heap t = p.textures.get(i);
            int left = grid.x(i), top = grid.y(i) + (p.height - t.height()) * grid.step / 2;
            for (int y = Math.max(0, -top); y < Math.min(t.height() * grid.step, height - top); y++) {
                for (int x = Math.max(0, -left); x < Math.min(t.width() * grid.step, width - left); x++) {
                    out[(top + y) * width + left + x] = t.argb()[y / grid.step * t.width() + x / grid.step];
                }
            }
        }
        return new Image(width, height, out);
    }
}

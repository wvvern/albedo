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
import java.util.Arrays;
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
    private List<PixelBuffer.Heap> shown = Collections.emptyList();
    private List<Image> images = Collections.emptyList();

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

    Block block() {
        Painted last = picture.last();
        return last == null || last.speed > 0 ? Block.moving(Block.Size.NORMAL, this) : Block.preview(Block.Size.NORMAL, this);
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
        Painted p = picture.of(key(width, height, canvas.scale()));
        if (p == null || p.textures.isEmpty()) return;
        keep(p.textures);
        Grid grid = grid(p, width, height, canvas.scale());
        for (int i = 0; i < Math.min(grid.shown, images.size()); i++) {
            Image img = images.get(i);
            int w = img.width * grid.step, h = img.height * grid.step;
            canvas.image(img, grid.x(i), grid.y(i) + (p.height * grid.step - h) / 2, w, h);
        }
    }

    /** The game gets a new image only for a texture with other pixels. */
    private void keep(List<PixelBuffer.Heap> next) {
        if (next == shown) return;
        List<Image> made = new ArrayList<Image>(next.size());
        for (int i = 0; i < next.size(); i++) {
            PixelBuffer.Heap t = next.get(i);
            boolean same = i < shown.size() && Arrays.equals(t.argb(), shown.get(i).argb());
            made.add(same ? images.get(i) : new Image(t.width(), t.height(), t.argb()));
        }
        images = made;
        shown = next;
    }
}

package dev.albedo.core.menu;

import dev.albedo.core.PixelBuffer;
import dev.albedo.core.config.Profile;

import java.util.concurrent.Executor;
import java.util.function.BooleanSupplier;

/**
 * One picture of the menu. It is painted on another thread, where the newest wish wins, and kept until something changes.
 * Every other method is for the client thread.
 */
public final class Picture {
    interface Painter {
        /** @return null when {@code stale} says that nobody wants the picture anymore */
        PixelBuffer.Heap paint(Profile p, Size size, long time, BooleanSupplier stale);
    }

    /** In pixels, where a unit of the menu has so many of them. */
    static final class Size {
        final int w, h, unit;

        Size(int w, int h, int unit) {
            this.w = w;
            this.h = h;
            this.unit = unit;
        }
    }

    private static final class Wish {
        final Profile profile;
        final Size size;
        final int stamp;
        final long time;

        Wish(Profile profile, Size size, int stamp, long time) {
            this.profile = profile;
            this.size = size;
            this.stamp = stamp;
            this.time = time;
        }

        boolean is(Profile p, int w, int h, int unit, int stamp, long time) {
            return size.w == w && size.h == h && size.unit == unit && this.stamp == stamp && this.time == time && (profile == p || profile.equals(p));
        }
    }

    private final Painter painter;
    private final Executor worker;
    private final Pictures of;
    private volatile Wish wish;
    private volatile PixelBuffer.Heap done;
    private boolean working;

    Picture(Pictures of, Executor worker, Painter painter) {
        this.of = of;
        this.worker = worker;
        this.painter = painter;
    }

    /**
     * The picture of a profile in a size in pixels. Until it is ready this is the one before, or null when there is none. It
     * is another object only when the pixels changed, and a call without a change makes no object.
     */
    public PixelBuffer.Heap of(Profile p, int w, int h) { return of(p, w, h, 1, 0); }

    PixelBuffer.Heap of(Profile p, int w, int h, int unit) { return of(p, w, h, unit, 0); }

    PixelBuffer.Heap of(Profile p, int w, int h, int unit, long time) {
        int stamp = of.stamp();
        Wish last = wish;
        if (w > 0 && h > 0 && (last == null || !last.is(p, w, h, unit, stamp, time))) {
            // A picture that moves takes the next step only after the last one, so that a slow computer shows them all.
            if (last != null && last.time != time && working() && last.is(p, w, h, unit, stamp, last.time)) return done;
            wish = new Wish(p, new Size(w, h, unit), stamp, time);
            start();
        }
        return done;
    }

    private synchronized boolean working() { return working; }

    private synchronized void start() {
        if (working) return;
        working = true;
        worker.execute(this::work);
    }

    private void work() {
        Wish mine = wish;
        try {
            PixelBuffer.Heap next = painter.paint(mine.profile, mine.size, mine.time, () -> wish != mine);
            if (next != null && wish == mine) done = next;
        } catch (RuntimeException | OutOfMemoryError e) { // the picture before stays, and nothing tries the same again
            of.failed(e);
        }
        synchronized (this) {
            working = false;
            if (wish != mine) start();
        }
    }
}

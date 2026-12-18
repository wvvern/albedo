// Synced from settings-ui (Apache-2.0).
package dev.albedo.settingsui.api;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

public final class Image {
    private static final AtomicLong SERIALS = new AtomicLong();

    public final int width, height;
    public final long serial = SERIALS.incrementAndGet();
    private final int[] argb;

    public Image(int width, int height, int[] argb) {
        Objects.requireNonNull(argb, "argb");
        if (width <= 0 || height <= 0 || (long) width * height != argb.length) throw new IllegalArgumentException("pixel count");
        this.width = width;
        this.height = height;
        this.argb = argb;
    }

    public int[] argb() {
        return argb;
    }
}

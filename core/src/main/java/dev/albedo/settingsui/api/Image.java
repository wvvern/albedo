// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.api;

import java.util.concurrent.atomic.AtomicLong;

/** Pixels that never change. For a new look make a new one. */
public final class Image {
    private static final AtomicLong SERIALS = new AtomicLong();

    public final int width, height;
    /** Another one for each image, so that a texture is sent again only when it has to be. */
    public final long serial = SERIALS.incrementAndGet();
    private final int[] argb;

    /** argb: 0xAARRGGBB, rows from the top, which nobody changes after this call. */
    public Image(int width, int height, int[] argb) {
        if (argb.length != width * height) throw new IllegalArgumentException("pixel count");
        this.width = width;
        this.height = height;
        this.argb = argb;
    }

    public int[] argb() {
        return argb;
    }
}

package dev.albedo.core.sky;

import dev.albedo.core.DevMode;

/** The time of the sky layers that move, which each adapter writes into the sky block for each frame. */
public final class SkyClock {
    /** The time goes back to 0 after this many ms (one hour), so that a float keeps a precision of about 0.25 ms. */
    static final long PERIOD_MS = 3_600_000L;

    private SkyClock() {}

    /** The time in seconds with no wrap, for a slow move such as the turning sky, which a wrap would make jump. */
    public static double longSeconds() {
        // No DevMode.enabled() guard: a few calls a frame cost nothing, and the tests hold the clock through the hooks.
        return DevMode.hooks().skySeconds(System.nanoTime() / 1e9);
    }

    /** A time of {@link #longSeconds} in seconds, wrapped every {@link #PERIOD_MS} in double precision. */
    static double wrap(double seconds) {
        double period = PERIOD_MS / 1000.0;
        return seconds - period * Math.floor(seconds / period);
    }
}

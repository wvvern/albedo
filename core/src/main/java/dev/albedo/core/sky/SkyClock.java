package dev.albedo.core.sky;

import dev.albedo.core.DevMode;

public final class SkyClock {
    static final long PERIOD_MS = 3_600_000L;

    private SkyClock() {}

    public static double longSeconds() {
        // No DevMode.enabled() guard: a few calls a frame cost nothing, and the tests hold the clock through the hooks.
        return DevMode.hooks().skySeconds(System.nanoTime() / 1e9);
    }

    static double wrap(double seconds) {
        double period = PERIOD_MS / 1000.0;
        return seconds - period * Math.floor(seconds / period);
    }
}

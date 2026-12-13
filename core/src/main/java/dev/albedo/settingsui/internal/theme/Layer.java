// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.theme;

/** A color of the theme as a tint over the ground, so it also shows where the world shines through the ground. */
final class Layer {
    private static final int FULL = 255;

    private Layer() {}

    // The weakest tint that gives exactly the color over the opaque ground. Two of them over each other add up.
    static int over(int ground, int color) {
        int alpha = 0;
        for (int shift = 0; shift < 24; shift += 8) {
            int from = ground >> shift & FULL, by = (color >> shift & FULL) - from, room = by > 0 ? FULL - from : from;
            if (by != 0) alpha = Math.max(alpha, (Math.abs(by) * FULL + room - 1) / room);
        }
        if (alpha == 0) return 0;
        int tint = alpha << 24;
        for (int shift = 0; shift < 24; shift += 8) {
            int from = ground >> shift & FULL, by = (color >> shift & FULL) - from;
            tint |= Math.max(0, Math.min(FULL, Math.round(from + (float) by * FULL / alpha))) << shift;
        }
        return tint;
    }
}

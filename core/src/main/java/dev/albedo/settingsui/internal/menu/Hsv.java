// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import dev.albedo.settingsui.api.Image;

/** A color as hue, saturation and value, each from 0 to 1. */
final class Hsv {
    private static final int SQUARE_WIDTH = 128, SQUARE_HEIGHT = 56, OPAQUE = 0xFF000000;

    final float hue, saturation, value;

    Hsv(float hue, float saturation, float value) {
        this.hue = hue;
        this.saturation = saturation;
        this.value = value;
    }

    static Hsv of(int rgb) {
        float r = (rgb >> 16 & 255) / 255f, g = (rgb >> 8 & 255) / 255f, b = (rgb & 255) / 255f;
        float high = Math.max(r, Math.max(g, b)), size = high - Math.min(r, Math.min(g, b));
        float sixth = size == 0 ? 0 : high == r ? (g - b) / size : high == g ? (b - r) / size + 2 : (r - g) / size + 4;
        return new Hsv((sixth / 6 + 1) % 1, high == 0 ? 0 : size / high, high);
    }

    /** A gray has no hue of its own, and black no saturation: those stay as they were, so that the knobs do not jump. */
    static Hsv of(int rgb, Hsv before) {
        if (before == null) return of(rgb);
        if (before.rgb() == (rgb & 0xFFFFFF)) return before;
        Hsv now = of(rgb);
        return new Hsv(now.saturation > 0 && now.value > 0 ? now.hue : before.hue, now.value > 0 ? now.saturation : before.saturation, now.value);
    }

    int rgb() { return channel(5) << 16 | channel(3) << 8 | channel(1); }

    private int channel(int n) {
        float k = (n + hue * 6) % 6;
        return Math.round(255 * (value - value * saturation * Math.max(0, Math.min(Math.min(k, 4 - k), 1))));
    }

    /** More color to the right, brighter to the top. */
    static Image square(float hue) {
        int[] argb = new int[SQUARE_WIDTH * SQUARE_HEIGHT];
        for (int y = 0; y < SQUARE_HEIGHT; y++) {
            for (int x = 0; x < SQUARE_WIDTH; x++) {
                argb[y * SQUARE_WIDTH + x] = OPAQUE | new Hsv(hue, x / (SQUARE_WIDTH - 1f), 1 - y / (SQUARE_HEIGHT - 1f)).rgb();
            }
        }
        return new Image(SQUARE_WIDTH, SQUARE_HEIGHT, argb);
    }

    /** "#abc" and "AABBCC" too. Null for anything else. */
    static Integer read(String text) {
        String digits = text.trim().replace("#", "");
        if (digits.matches("[0-9a-fA-F]{3}")) digits = digits.replaceAll("(.)", "$1$1");
        return digits.matches("[0-9a-fA-F]{6}") ? Integer.valueOf(digits, 16) : null;
    }
}

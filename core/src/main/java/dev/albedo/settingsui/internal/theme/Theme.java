// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.theme;

import dev.albedo.settingsui.api.Canvas.Role;

import java.util.Arrays;
import java.util.function.IntPredicate;

/**
 * The colors that the ground and the accent of the player give, so that all words can be read over any world. Contrast is that of WCAG.
 * Copies of different versions show the same file, so a change of the formula changes the menu between two pages of two mods.
 */
public final class Theme {
    private static final int WHITE = 0xFFFFFF, BLACK = 0, ALERT = 0xE5636B, OPAQUE = 0xFF000000;
    private static final int STEPS = 200;
    private static final double TEXT = 7, WORDS = 4.5, EDGE = 3, WHITE_ON_FILL = 2.5;

    public final Look look;
    public final boolean dark;
    private final int[] solid = new int[Role.values().length], drawn = new int[solid.length];

    public Theme(Look look) {
        this.look = look;
        dark = luminance(look.ground) < 0.18;
        int away = dark ? 1 : -1, end = dark ? WHITE : BLACK, opacity = look.opacity;
        int ground = new Hsl(look.ground).move(-away, c -> dark ? luminance(c) <= 0.022 : luminance(c) >= 0.72);
        Hsl base = new Hsl(ground);
        double floor = Math.min(TEXT, 6 + (opacity - 80) / 10.0);
        // Weaker layers, until hover is not too bright and white or black words reach the floor on it.
        for (int n = 0; n <= STEPS; n++) {
            set(Role.RAISED, layer(base, dark ? 0.067 : -0.05, n));
            set(Role.HOVER, layer(base, dark ? 0.112 : -0.09, n));
            set(Role.LINE, layer(base, dark ? 0.148 : -0.2, n));
            boolean calm = !dark || luminance(solid(Role.HOVER)) <= 0.07;
            if (calm && reaches(end, floor, seen(ground, solid(Role.HOVER), opacity))) break;
        }
        int[] on = join(behind(ground, opacity), seen(ground, solid(Role.RAISED), opacity));
        int[] below = join(on, seen(ground, solid(Role.HOVER), opacity));
        Hsl ink = new Hsl(base.hue, Math.min(base.saturation, 0.18), 0);
        int quiet = ink.at(dark ? 0.655 : 0.34).move(away, c -> reaches(c, WORDS, below));
        int onFill = dark && contrast(WHITE, look.accent) < WHITE_ON_FILL ? BLACK : WHITE;
        int fill = onFill == BLACK ? look.accent : mix(look.accent, BLACK, c -> contrast(WHITE, c) >= WORDS);
        fill = mix(fill, end, c -> contrast(c, ground) >= EDGE);
        set(Role.GROUND, ground);
        set(Role.TEXT, ink.at(dark ? 0.93 : 0.10).move(away, c -> reaches(c, floor, below) && contrast(c, quiet) >= 1.5));
        set(Role.QUIET, quiet);
        set(Role.ACCENT, new Hsl(look.accent).move(away, c -> reaches(c, WORDS, on)));
        set(Role.ALERT, new Hsl(ALERT).move(away, c -> reaches(c, WORDS, on)));
        set(Role.FILL, fill);
        set(Role.FILL_HOVER, mix(fill, BLACK, 24));
        set(Role.ON_FILL, onFill);
        for (Role role : Role.values()) drawn[role.ordinal()] = OPAQUE | solid(role);
        drawn[Role.GROUND.ordinal()] = (int) Math.round(opacity * 2.55) << 24 | ground;
        for (Role role : new Role[] {Role.RAISED, Role.HOVER, Role.LINE}) drawn[role.ordinal()] = Layer.over(ground, solid(role));
    }

    /** As it is drawn: the ground with its opacity, and raised, hover and line as layers over it. */
    public int color(Role role) { return drawn[role.ordinal()]; }

    /** A layer over another one, which then looks as the upper one over the ground. */
    public int over(Role below, Role above) { return Layer.over(solid(below), solid(above)); }

    /** Opaque, for what lies over other things. */
    public int opaque(Role role) { return OPAQUE | solid(role); }

    int solid(Role role) { return solid[role.ordinal()]; }

    private void set(Role role, int rgb) { solid[role.ordinal()] = rgb; }

    private static int layer(Hsl base, double by, int n) {
        return base.at(base.lightness + by * (STEPS - n) / STEPS).rgb();
    }

    // ---- what lies behind a word

    /** The ground over a black and a white world, and opaque. */
    private static int[] behind(int ground, int opacity) {
        return new int[] {over(ground, opacity, BLACK), over(ground, opacity, WHITE), ground};
    }

    private static int[] seen(int ground, int color, int opacity) {
        int tint = Layer.over(ground, color), alpha = tint >>> 24;
        int[] seen = behind(ground, opacity);
        for (int i = 0; i < seen.length; i++) {
            int below = seen[i];
            seen[i] = channels(shift -> (part(below, shift) * (255.0 - alpha) + part(tint, shift) * alpha) / 255);
        }
        return seen;
    }

    private static int over(int ground, int opacity, int world) {
        return channels(shift -> (opacity * part(ground, shift) + (100.0 - opacity) * part(world, shift)) / 100);
    }

    private static int[] join(int[] a, int[] b) {
        int[] all = Arrays.copyOf(a, a.length + b.length);
        System.arraycopy(b, 0, all, a.length, b.length);
        return all;
    }

    // ---- contrast

    private static boolean reaches(int color, double floor, int... grounds) {
        for (int ground : grounds) if (contrast(color, ground) < floor) return false;
        return true;
    }

    static double contrast(int a, int b) {
        double x = luminance(a), y = luminance(b);
        return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05);
    }

    static double luminance(int rgb) {
        return 0.2126 * light(part(rgb, 16)) + 0.7152 * light(part(rgb, 8)) + 0.0722 * light(part(rgb, 0));
    }

    private static double light(int channel) {
        double v = channel / 255.0;
        return v <= 0.04045 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }

    // ---- colors

    private interface Channel {
        double at(int shift);
    }

    private static int channels(Channel channel) {
        return round(channel.at(16)) << 16 | round(channel.at(8)) << 8 | round(channel.at(0));
    }

    private static int round(double channel) { return (int) Math.floor(channel + 0.5); }

    private static int part(int rgb, int shift) { return rgb >> shift & 255; }

    private static int mix(int color, int other, int n) {
        return channels(shift -> (part(color, shift) * (double) (STEPS - n) + part(other, shift) * n) / STEPS);
    }

    private static int mix(int color, int other, IntPredicate enough) {
        int n = 0;
        while (n < STEPS && !enough.test(mix(color, other, n))) n++;
        return mix(color, other, n);
    }

    private static final class Hsl {
        // hue from 0 to 12.
        final double hue, saturation, lightness;

        Hsl(double hue, double saturation, double lightness) {
            this.hue = hue;
            this.saturation = saturation;
            this.lightness = lightness;
        }

        Hsl(int rgb) {
            double r = part(rgb, 16) / 255.0, g = part(rgb, 8) / 255.0, b = part(rgb, 0) / 255.0;
            double high = Math.max(r, Math.max(g, b)), low = Math.min(r, Math.min(g, b)), size = high - low;
            lightness = (high + low) / 2;
            double sixth = size == 0 ? 0 : high == r ? (g - b) / size + 6 : high == g ? (b - r) / size + 2 : (r - g) / size + 4;
            hue = sixth * 2 % 12;
            saturation = size == 0 ? 0 : size / (1 - Math.abs(2 * lightness - 1));
        }

        Hsl at(double newLightness) { return new Hsl(hue, saturation, newLightness); }

        int rgb() {
            double l = Math.min(1, Math.max(0, lightness)), a = saturation * Math.min(l, 1 - l);
            return channels(shift -> {
                double k = ((shift == 16 ? 0 : shift == 8 ? 8 : 4) + hue) % 12;
                return 255 * (l - a * Math.max(-1, Math.min(Math.min(k - 3, 9 - k), 1)));
            });
        }

        /** Lighter or darker in small steps until it is good enough, white or black. */
        int move(int direction, IntPredicate enough) {
            for (int n = 0;; n++) {
                int color = at(lightness + (double) direction * n / STEPS).rgb();
                if (color == (direction > 0 ? WHITE : BLACK) || enough.test(color)) return color;
            }
        }
    }
}

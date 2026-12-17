// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.theme;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class Theme {
    public static final List<Theme> ALL = Collections.unmodifiableList(Arrays.asList(
        new Theme("Tokyo Night", "16161e 191a24 1c1d29 1f2130 272a3d 31354c 101017 d5dcf7 9aa5ce 7f89b3",
            "7aa2f7 11131c a9b1d617 a9b1d61f a9b1d63d 7aa2f7a0 f7768e 05060cb0 101017 272a3d"),
        new Theme("Dark", "0c0c0e 101012 131316 17171a 1e1e22 28282d 08080a f4f4f5 a1a1aa 85858f",
            "fafafa 18181b ffffff14 ffffff17 ffffff30 ffffff59 f87171 00000099 08080a 1e1e22"),
        new Theme("Light", "ffffff fafafa ffffff ffffff f4f4f5 eaeaec e8e8ec 18181b 52525b 62626c",
            "18181b ffffff 18181b14 18181b1f 18181b12 18181b59 cf2020 00000033 3b3e47 eaeaec"),
        new Theme("Solarized", "002b36 012f3a 04343f 073642 0b414e 114c5a 00222b eee8d5 9fb0b0 86a0a6",
            "2aa198 00212a 93a1a11f 93a1a126 93a1a14d 2aa198a0 ff8583 000c12a0 00222b 0b414e"),
        new Theme("Nord", "2a303c 2e3440 323946 363d4b 3f4757 4a5365 242a35 eceff4 b6bfcf 9aa6bb",
            "88c0d0 242a35 d8dee91a d8dee91f d8dee940 88c0d0a0 f0a0a8 12161eb0 242a35 3f4757"),
        new Theme("Ros\u00e9 Pine", "191724 1c1a29 1f1d2e 242236 2d2a41 38354f 12101b e6e3f7 a9a5c4 8b87a9",
            "ebbcba 231b2b e0def417 e0def41c e0def43b ebbcbaa0 eb6f92 080610b0 12101b 2d2a41")));

    public static final int BEHIND = 0x4D000000, NEAR_WINDOW = 0x33000000, NEAR_POPUP = 0x22000000;
    public static final int TRACK = 0x4D;

    public final String name;
    public final Grounds solid, glass;
    public final int control, hover, sunk;
    public final int chosen;
    public final int ink, quiet, faint;
    public final int accent, onAccent;
    public final int line, edge, top, ring;
    public final int bad, shade, picture;

    private Theme(String name, String surfaces, String others) {
        this.name = name;
        String[] surfaceHex = surfaces.split(" "), colorHex = others.split(" ");
        solid = new Grounds(argb(surfaceHex[0]), argb(surfaceHex[1]), argb(surfaceHex[2]), argb(surfaceHex[3]));
        glass = solid.glass();
        control = argb(surfaceHex[4]);
        hover = argb(surfaceHex[5]);
        sunk = argb(surfaceHex[6]);
        ink = argb(surfaceHex[7]);
        quiet = argb(surfaceHex[8]);
        faint = argb(surfaceHex[9]);
        accent = argb(colorHex[0]);
        onAccent = argb(colorHex[1]);
        line = argb(colorHex[2]);
        edge = argb(colorHex[3]);
        top = argb(colorHex[4]);
        ring = argb(colorHex[5]);
        bad = argb(colorHex[6]);
        shade = argb(colorHex[7]);
        picture = argb(colorHex[8]);
        chosen = argb(colorHex[9]);
    }

    public int faint(int opacity) { return opacity << 24 | faint & 0xFFFFFF; }

    public static final class Grounds {
        private static final int GLASS = 0xCC, TINT = 0x80, POPUP = 0xEB, OPAQUE = 0xFF;

        public final int window, side, card, popup;

        private Grounds(int window, int side, int card, int popup) {
            this.window = window;
            this.side = side;
            this.card = card;
            this.popup = popup;
        }

        // Solve for semi-transparent tint over window so compositing matches solid colors on a window-colored backdrop.
        private Grounds glass() {
            return new Grounds(GLASS << 24 | window & 0xFFFFFF, tint(side, TINT), tint(card, TINT), tint(popup, POPUP));
        }

        private int tint(int argb, int alpha) {
            int tint = alpha << 24;
            for (int shift = 0; shift < 24; shift += 8) {
                int below = window >> shift & 255, above = argb >> shift & 255;
                tint |= Math.max(0, Math.min(255, below + Math.round((above - below) * OPAQUE / (float) alpha))) << shift;
            }
            return tint;
        }
    }

    private static int argb(String hex) {
        int rgb = Integer.parseInt(hex.substring(0, 6), 16), alpha = hex.length() == 6 ? 0xFF : Integer.parseInt(hex.substring(6), 16);
        return alpha << 24 | rgb;
    }

    public static Theme of(String name) {
        for (Theme each : ALL) if (each.name.equals(name)) return each;
        return ALL.get(0);
    }
}

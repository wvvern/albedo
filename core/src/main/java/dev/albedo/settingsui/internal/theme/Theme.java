// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.theme;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** The colors of the menu. One more line in ALL is one more theme. */
public final class Theme {
    /** The first one is that of a player who has chosen none. Colors in the order of the constructor, as RRGGBB or RRGGBBAA. */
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

    /** The same in all themes: what darkens the game, then the shadow close to the window, and to what lies over the page. */
    public static final int BEHIND = 0x4D000000, NEAR_WINDOW = 0x33000000, NEAR_POPUP = 0x22000000;
    /** How strong the track of a slider is, and a scroll bar, see faint. */
    public static final int TRACK = 0x4D;

    /** Also what the file says, so it never changes. */
    public final String name;
    /** The grounds of the window without the game behind them, and those that let it through. */
    public final Grounds solid, glass;
    /** As 0xAARRGGBB: buttons, the same under the mouse, fields. */
    public final int control, hover, sunk;
    /** Behind the chosen row of a list: as a button, but a container can be too light for that. */
    public final int chosen;
    /** Text, quiet text, and the hints and arrows that are quieter still. */
    public final int ink, quiet, faint;
    /** What is on, and what stands on it. */
    public final int accent, onAccent;
    /** Dividers, the border of every raised thing, its upper side, and the ring around what has the keyboard. */
    public final int line, edge, top, ring;
    /** What takes something away, the shadow of the window, and the ground of a picture, which is dark also in a light theme. */
    public final int bad, shade, picture;

    private Theme(String name, String surfaces, String others) {
        this.name = name;
        String[] a = surfaces.split(" "), b = others.split(" ");
        solid = new Grounds(argb(a[0]), argb(a[1]), argb(a[2]), argb(a[3]));
        glass = solid.glass();
        control = argb(a[4]);
        hover = argb(a[5]);
        sunk = argb(a[6]);
        ink = argb(a[7]);
        quiet = argb(a[8]);
        faint = argb(a[9]);
        accent = argb(b[0]);
        onAccent = argb(b[1]);
        line = argb(b[2]);
        edge = argb(b[3]);
        top = argb(b[4]);
        ring = argb(b[5]);
        bad = argb(b[6]);
        shade = argb(b[7]);
        picture = argb(b[8]);
        chosen = argb(b[9]);
    }

    /** The color of hints, less than opaque. */
    public int faint(int opacity) { return opacity << 24 | faint & 0xFFFFFF; }

    /** What lies below everything else. */
    public static final class Grounds {
        private static final int GLASS = 0xCC, TINT = 0x80, POPUP = 0xEB, OPAQUE = 0xFF;

        /** The window, then what lies on it: the list at the side and the foot, containers. Then what opens over it. */
        public final int window, side, card, popup;

        private Grounds(int window, int side, int card, int popup) {
            this.window = window;
            this.side = side;
            this.card = card;
            this.popup = popup;
        }

        /**
         * 20 % of what is behind shows through the window. What lies on it is only a tint, because it would close it otherwise. All of them look
         * as here when what is behind the window has the color of the window.
         */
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

    /** The first one for a name that this version does not have. */
    public static Theme of(String name) {
        for (Theme each : ALL) if (each.name.equals(name)) return each;
        return ALL.get(0);
    }
}

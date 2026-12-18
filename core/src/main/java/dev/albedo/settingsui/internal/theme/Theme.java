// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.theme;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** The colors of the menu. One more line in ALL is one more theme. */
public final class Theme {
    /** The first one is that of a player who has chosen none. Colors in the order of the constructor, as RRGGBB or RRGGBBAA. */
    public static final List<Theme> ALL = Collections.unmodifiableList(Arrays.asList(
        new Theme("Tokyo Night", "131521 181b2a 1f2336 23273c 2b3048 363c59 0e101a e0e7ff 9eaad6 808db8",
            "7aa2f7 0e111c b4c2f01a b4c2f028 c6d4f838 7aa2f7b8 f7768e 03040ad0 0d0f18 2b314a"),
        new Theme("Dark", "0c0d10 121318 181a21 1e2028 252832 303440 08090c f6f7fa a5a8b4 878b99",
            "fafafa 121318 e8ecff16 e8ecff22 ffffff38 ffffff66 f87171 000000c0 08090c 252832"),
        new Theme("Light", "eff1f5 f6f7fa ffffff ffffff f8f9fc e9ecf2 e4e7ee 16181f 454856 545868",
            "16181f ffffff 16181f16 16181f28 16181f12 16181f66 cf2020 00000038 2b2f3a e8ebf2"),
        new Theme("Solarized", "002530 022d3a 063644 093c4b 0f4656 165365 001c24 f2ecd8 a3b5b5 8aa4aa",
            "2aa198 001e26 93b0b01e 93b0b02c c4e6e644 2aa198b8 ff8583 00090ec8 001c24 104858"),
        new Theme("Nord", "242934 2a303d 313847 363e4e 3f4859 4b5569 1d222b f0f4f8 bcc6d6 9faec4",
            "88c0d0 1d222b d8dee91a d8dee928 eceff444 88c0d0b8 f0a0a8 0c1018c8 1d222b 3f4859"),
        new Theme("Ros\u00e9 Pine", "151320 1b1929 221f33 28253c 312d48 3d3858 100e18 ece9fc b0accb 928eb0",
            "ebbcba 1f1828 e0def41a e0def428 f2f0ff40 ebbcbab8 eb6f92 05040ac8 100e18 312d48")));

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
    public int faint(int opacity) { return (opacity & 0xFF) << 24 | faint & 0xFFFFFF; }

    /** Whether the window surface is light rather than dark (Rec. 601 luminance). */
    public boolean isLight() {
        int r = solid.window >> 16 & 0xFF, g = solid.window >> 8 & 0xFF, b = solid.window & 0xFF;
        return r * 299 + g * 587 + b * 114 > 128_000;
    }

    /** What lies below everything else. */
    public static final class Grounds {
        private static final int GLASS = 0xCC, TINT = 0x80, POPUP = 0xF0, OPAQUE = 0xFF;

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

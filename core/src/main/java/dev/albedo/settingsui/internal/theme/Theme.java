// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.theme;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** The colors of the menu. One more line in ALL is one more theme. */
public final class Theme {
    /** The first one is that of a player who has chosen none. Colors in the order of the fields, as RRGGBB or RRGGBBAA. */
    public static final List<Theme> ALL = Collections.unmodifiableList(Arrays.asList(
        new Theme("Tokyo Night", "16161e 191a24 1c1d29 1f2130 272a3d 31354c 101017 d5dcf7 9aa5ce 7f89b3",
            "7aa2f7 11131c a9b1d617 a9b1d61f a9b1d63d 7aa2f7a0 f7768e 05060cb0"),
        new Theme("Dark", "0c0c0e 101012 131316 17171a 1e1e22 28282d 08080a f4f4f5 a1a1aa 85858f",
            "fafafa 18181b ffffff14 ffffff17 ffffff30 ffffff59 f87171 00000099"),
        new Theme("Light", "ffffff fafafa ffffff ffffff f4f4f5 eaeaec f1f1f3 18181b 5d5d66 6b6b75",
            "18181b ffffff 18181b14 18181b1f 18181b12 18181b59 cf2020 00000033"),
        new Theme("Solarized", "002b36 012f3a 04343f 073642 0b414e 114c5a 00222b eee8d5 9fb0b0 86a0a6",
            "2aa198 00212a 93a1a11f 93a1a126 93a1a14d 2aa198a0 ff8583 000c12a0"),
        new Theme("Nord", "2a303c 2e3440 323946 363d4b 3f4757 4a5365 242a35 eceff4 b6bfcf 9aa6bb",
            "88c0d0 242a35 d8dee91a d8dee91f d8dee940 88c0d0a0 f0a0a8 12161eb0"),
        new Theme("Ros\u00e9 Pine", "191724 1c1a29 1f1d2e 242236 2d2a41 38354f 12101b e6e3f7 a9a5c4 8b87a9",
            "ebbcba 231b2b e0def417 e0def41c e0def43b ebbcbaa0 eb6f92 080610b0")));

    /** Also what the file says, so it never changes. */
    public final String name;
    /** As 0xAARRGGBB: the window, the list at the side, containers, what opens over the page, buttons, the same under the mouse, fields. */
    public final int ground, side, card, popup, control, hover, sunk;
    /** Text, quiet text, and the hints and arrows that are quieter still. */
    public final int ink, quiet, faint;
    /** What is on, and what stands on it. */
    public final int accent, onAccent;
    /** Dividers, the border of every raised thing, its upper side, and the ring around what has the keyboard. */
    public final int line, edge, top, ring;
    /** What takes something away, and the shadow of the window. */
    public final int bad, shade;

    private Theme(String name, String surfaces, String others) {
        this.name = name;
        String[] a = surfaces.split(" "), b = others.split(" ");
        ground = argb(a[0]);
        side = argb(a[1]);
        card = argb(a[2]);
        popup = argb(a[3]);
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

    /** A picture keeps a dark ground in a light theme. */
    public int picture() { return this == of("Light") ? 0xFF3B3E47 : sunk; }
}

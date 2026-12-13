// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.theme;

import java.util.Objects;

/** What the player picked for the menu. */
public final class Look {
    public static final int MIN_OPACITY = 80, MAX_OPACITY = 100;
    public static final Look DEFAULT = new Look(0x121519, 0x4D8EFF, 95);

    /** As 0xRRGGBB. */
    public final int ground, accent;
    /** Percent. */
    public final int opacity;

    public Look(int ground, int accent, int opacity) {
        this.ground = ground;
        this.accent = accent;
        this.opacity = opacity;
    }

    public Look withColors(int newGround, int newAccent) { return new Look(newGround, newAccent, opacity); }

    public Look withOpacity(int percent) { return new Look(ground, accent, percent); }

    @Override
    public boolean equals(Object other) {
        return other instanceof Look && ((Look) other).ground == ground && ((Look) other).accent == accent && ((Look) other).opacity == opacity;
    }

    @Override public int hashCode() { return Objects.hash(ground, accent, opacity); }
}

// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.theme;

import java.util.Objects;

/** What the player picked for the menu. */
public final class Look {
    public static final int MIN_OPACITY = 80, MAX_OPACITY = 100;
    public static final Look DEFAULT = new Look(Preset.ALL.get(0).name, 0, 95);

    /** The name of a theme, which a newer version can have put into the file. */
    public final String theme;
    /** Real pixels for each unit of the menu. 0: as many as the game has. */
    public final int scale;
    /** Percent. */
    public final int opacity;

    Look(String theme, int scale, int opacity) {
        this.theme = theme;
        this.scale = scale;
        this.opacity = opacity;
    }

    public Look withTheme(String name) { return new Look(name, scale, opacity); }

    public Look withScale(int pixels) { return new Look(theme, pixels, opacity); }

    public Look withOpacity(int percent) { return new Look(theme, scale, percent); }

    @Override
    public boolean equals(Object other) {
        return other instanceof Look && ((Look) other).theme.equals(theme) && ((Look) other).scale == scale && ((Look) other).opacity == opacity;
    }

    @Override public int hashCode() { return Objects.hash(theme, scale, opacity); }
}

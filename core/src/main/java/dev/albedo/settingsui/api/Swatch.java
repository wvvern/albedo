// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.api;

/** A small square with a real color. */
public final class Swatch {
    /** Nothing was set. */
    public static final Swatch EMPTY = new Swatch(0, false);
    /** It is not shown in the game. */
    public static final Swatch HIDDEN = new Swatch(0, true);

    private final int rgb;
    private final boolean hidden;

    private Swatch(int rgb, boolean hidden) {
        this.rgb = rgb;
        this.hidden = hidden;
    }

    /** The alpha does not count. */
    public static Swatch of(int rgb) {
        return new Swatch(0xFF000000 | rgb, false);
    }

    /** 0 without a color, else with the alpha 255. */
    public int argb() { return rgb; }

    public boolean isHidden() { return hidden; }
}

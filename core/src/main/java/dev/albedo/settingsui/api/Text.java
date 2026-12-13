// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.api;

import dev.albedo.settingsui.internal.text.Words;

import java.util.Arrays;

/** Words on the screen. All words of a page have a key in the language files; only names from outside are data. */
public final class Text {
    private static final double DIGITS = 10_000;

    private final String key;
    private final Object[] args;

    private Text(String key, Object... args) {
        this.key = key;
        this.args = args;
    }

    /**
     * Text in the language of the player: from the language files that the game read, else from the file en_us.json of the mod. %s in it stands
     * for the next of the arguments, %2$s for the second one.
     */
    public static Text of(String key, Object... args) {
        return new Text(key, args);
    }

    /** A name that nobody translates: of a profile, a font, a file, a sound. */
    public static Text data(String name) {
        return new Text(null, name);
    }

    public static Text percent(double number) { return of("albedo.ui.percent", plain(number)); }

    public static Text degrees(double number) { return of("albedo.ui.degrees", plain(number)); }

    /** With a plus sign above 0. */
    public static Text signedDegrees(double number) { return of("albedo.ui.degrees", (number > 0 ? "+" : "") + plain(number)); }

    /** A number, with a plus sign above 0. */
    public static Text signed(double number) { return data((number > 0 ? "+" : "") + plain(number)); }

    public static Text number(double number) { return data(plain(number)); }

    private static String plain(double number) {
        double rounded = Math.round(number * DIGITS) / DIGITS;
        return rounded == Math.rint(rounded) ? String.valueOf((long) rounded) : String.valueOf(rounded);
    }

    public boolean isData() { return key == null; }

    /** Null for data. */
    public String key() { return key; }

    /** The words as the player reads them. */
    public String get() {
        return key == null ? (String) args[0] : Words.of(key, args);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Text && String.valueOf(key).equals(String.valueOf(((Text) other).key)) && Arrays.equals(args, ((Text) other).args);
    }

    @Override public int hashCode() { return 31 * String.valueOf(key).hashCode() + Arrays.hashCode(args); }

    @Override public String toString() { return get(); }
}

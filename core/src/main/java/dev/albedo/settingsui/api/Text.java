// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.api;

import dev.albedo.settingsui.internal.text.Words;

import java.util.Arrays;
import java.util.Objects;

public final class Text {
    private static final double DIGITS = 10_000;

    private final String key;
    private final Object[] args;

    private Text(String key, Object... args) {
        this.key = key;
        this.args = args;
    }

    public static Text of(String key, Object... args) {
        Objects.requireNonNull(key, "key");
        return new Text(key, args == null ? new Object[0] : args.length == 0 ? args : args.clone());
    }

    public static Text data(String name) {
        return new Text(null, name);
    }

    public static Text percent(double number) { return of("albedo.ui.percent", plain(number)); }

    public static Text degrees(double number) { return of("albedo.ui.degrees", plain(number)); }

    public static Text signedDegrees(double number) { return of("albedo.ui.degrees", (number > 0 ? "+" : "") + plain(number)); }

    public static Text signed(double number) { return data((number > 0 ? "+" : "") + plain(number)); }

    public static Text number(double number) { return data(plain(number)); }

    private static String plain(double number) {
        double rounded = Math.round(number * DIGITS) / DIGITS;
        return rounded == Math.rint(rounded) ? String.valueOf((long) rounded) : String.valueOf(rounded);
    }

    public boolean isData() { return key == null; }

    public String key() { return key; }

    public String get() {
        return key == null ? (String) args[0] : Words.of(key, args);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Text && Objects.equals(key, ((Text) other).key) && Arrays.equals(args, ((Text) other).args);
    }

    @Override public int hashCode() { return 31 * Objects.hashCode(key) + Arrays.hashCode(args); }

    @Override public String toString() { return get(); }
}

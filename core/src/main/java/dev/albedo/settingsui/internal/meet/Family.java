// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.meet;

// tools/sync.py substitutes the "wvvern" literal in NAME with mod_author; FIRST avoids substitution via concatenation.
public final class Family {
    public static final String NAME = "wvvern";
    private static final String FIRST = "wvv" + "ern";
    public static final String KEY = NAME.equals(FIRST) ? "Mod settings" : "Mod settings (" + NAME + ")";
    public static final String DEFAULT_KEY = "key.keyboard.f9";

    private Family() {}
}

// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.meet;

/**
 * Copies of every version meet under this name and share this key. The sync tool puts the author of the mod here, so that the mods of
 * others are a family of their own. Nothing here may change any more after the first release of a mod.
 */
public final class Family {
    public static final String NAME = "wvvern";
    private static final String FIRST = "wvv" + "ern";
    /** The id of the key is what the controls show: the game shows an id without a translation as it is. */
    public static final String KEY = NAME.equals(FIRST) ? "Mod settings" : "Mod settings (" + NAME + ")";
    public static final String DEFAULT_KEY = "key.keyboard.f9";

    private Family() {}
}

// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.api;

import java.util.Collections;
import java.util.Map;

/** What a mod tells the menu about itself. Every call comes on the client thread. */
public interface InstalledMod {
    /** The id of the mod, which is also the name of its folder in assets/. */
    String id();

    Text name();

    /** Stands for the mod where it has no picture. */
    Icon icon();

    /**
     * The PNG file in the jar of the mod that shows its real icon, 256 pixels wide, which is enough for every window. Without such a file the menu
     * shows icon().
     */
    default String picture() { return "/" + id() + "-icon.png"; }

    boolean isOn();

    /** Turns the mod on or off at once. */
    void turn(boolean on);

    /** The settings of the mod, made new each time that the player opens them. */
    Pages pages(Menu menu);

    /**
     * The keys that the mod uses in the game: what each does, in words that are clear in the menus of other mods ("Albedo on, off"), and its key
     * such as "key.keyboard.f6", or null.
     */
    default Map<Text, String> keys() {
        return Collections.emptyMap();
    }
}

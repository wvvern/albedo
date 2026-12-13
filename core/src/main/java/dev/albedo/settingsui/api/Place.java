// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.api;

import dev.albedo.settingsui.internal.page.PlaceData;

/** A word in the list at the side. */
public interface Place {
    static Place of(Text name, String... path) {
        return new PlaceData(name, path, null);
    }

    /** A word that does something, such as "+ Add a font". */
    static Place action(Text name, Runnable action) {
        return new PlaceData(name, new String[0], action).quiet();
    }

    /** The page with everything that the player changed. The menu makes it, and shows the number of changes beside the word. */
    static Place changes() {
        return PlaceData.changes();
    }

    /** More room above. */
    Place gap();

    Place swatch(Swatch swatch);

    Place quiet();

    /** Something is wrong with it. */
    Place wrong();
}

// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.api;

import dev.albedo.settingsui.internal.page.PlaceData;

/** An entry of the list at the side. */
public interface Place {
    static Place of(Text name, Icon icon, String... path) { return new PlaceData(name, icon, path); }

    /** A line above: here begins a group. */
    Place gap();

    /** The one that opens at first, in place of the one at the top. */
    Place first();
}

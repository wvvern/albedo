// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.api;

import dev.albedo.settingsui.internal.page.PlaceData;

public interface Place {
    static Place of(Text name, Icon icon, String... path) { return new PlaceData(name, icon, path); }

    Place gap();

    Place first();
}

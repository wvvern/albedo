// Synced from settings-ui (Apache-2.0).
package dev.albedo.settingsui.api;

import java.util.Collections;
import java.util.Map;

public interface InstalledMod {
    String id();

    Text name();

    Icon icon();

    default String picture() { return "/" + id() + "-icon.png"; }

    boolean isOn();

    void turn(boolean on);

    Pages pages(Menu menu);

    default Map<Text, String> keys() {
        return Collections.emptyMap();
    }
}

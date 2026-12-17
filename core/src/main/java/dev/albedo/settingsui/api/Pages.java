// Synced from settings-ui (Apache-2.0).
package dev.albedo.settingsui.api;

import java.util.List;

public interface Pages {
    Store<?> store();

    List<Place> places();

    Page page(List<String> path);
}

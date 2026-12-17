// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.api;

import java.util.List;

public interface Pages {
    Store<?> store();

    List<Place> places();

    Page page(List<String> path);
}

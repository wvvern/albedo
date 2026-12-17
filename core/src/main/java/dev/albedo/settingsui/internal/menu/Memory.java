// Synced from settings-ui (Apache-2.0).
package dev.albedo.settingsui.internal.menu;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class Memory {
    List<String> path;
    float scroll, side;
    final Set<String> open = new HashSet<>();
}

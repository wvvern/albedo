// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class Memory {
    List<String> path;
    float scroll, side;
    final Set<String> open = new HashSet<>();
}

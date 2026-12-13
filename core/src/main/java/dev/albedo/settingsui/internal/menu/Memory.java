// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** What the menu of one mod still knows when it opens again, until the game ends. */
final class Memory {
    /** Null before the first page. */
    List<String> path;
    /** By the path of the page. */
    final Map<String, Float> scroll = new HashMap<>();
    /** Open or not, by the path of the page and the id of the fold. */
    final Map<String, Boolean> folds = new HashMap<>();
}

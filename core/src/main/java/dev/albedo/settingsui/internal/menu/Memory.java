// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** What the menu of one mod still knows when it opens again, until the game ends. */
final class Memory {
    /** Null before the first page. */
    List<String> path;
    /** How far the page and the list at the side are scrolled, in units. */
    float scroll, side;
    /** The rows that the player opened, by the path of the page and their id. */
    final Set<String> open = new HashSet<>();
}

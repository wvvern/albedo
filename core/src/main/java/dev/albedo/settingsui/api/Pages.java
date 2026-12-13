// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.api;

import java.util.List;

/**
 * The settings of one mod. The menu asks for the places and the open page after each input and each client tick, so these calls only read
 * and never change anything. What only the menu needs, such as the text of a search, can be a field of the class.
 */
public interface Pages {
    /** Where all changes go. The same one each time, so that Undo still works when the menu opens again. */
    Store<?> store();

    /** The list at the side. The one that is Place.first opens first, else the one at the top, also in place of a page that is gone. */
    List<Place> places();

    /**
     * The page of a path, such as ["blocks", "exceptions", "12"], or null when there is no such thing any more. Back goes to the path without
     * its last word.
     */
    Page page(List<String> path);
}

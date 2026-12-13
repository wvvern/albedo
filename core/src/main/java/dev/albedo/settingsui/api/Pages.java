// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.api;

import dev.albedo.settingsui.internal.page.PlaceData;

import java.util.List;

/**
 * The settings of one mod. The menu asks for the places and the open page after each input and each client tick, so these calls only read
 * and never change anything. What only the menu needs, such as the text of a filter, can be a field of the class.
 */
public interface Pages {
    /** Where all changes go. The same one each time, so that Undo still works when the menu opens again. */
    Store<?> store();

    /** The list at the side. */
    List<Place> places();

    /** The path that opens first, and in place of a page that is gone. */
    default List<String> first() {
        return PlaceData.first(places());
    }

    /** The page of a path, such as ["blocks", "fluids"], or null when there is no such thing any more. */
    Page page(List<String> path);

    /**
     * The rows of the page Changes. found has what the menu found by itself: every row of every place and tab that differs from its base,
     * under headings. A mod can add to it or give a list of its own.
     */
    default List<Row> changes(List<Row> found) {
        return found;
    }
}

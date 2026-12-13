// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.api;

import dev.albedo.settingsui.internal.page.CellData;

/** One of the names of Row.cells. */
public interface Cell {
    static Cell of(Text name, Runnable action) {
        return new CellData(name, action);
    }

    Cell chosen(boolean chosen);

    Cell swatch(Swatch swatch);

    /** A quiet word at the right. */
    Cell note(Text note);

    Cell quiet();

    /** A technical name, such as the id of a texture. It shows with the mouse or the keyboard on the cell. */
    Cell detail(String technicalName);
}

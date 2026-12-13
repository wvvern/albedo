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

    /** The name as a picture, such as that of a font in its own letters. The menu gives it the color of the name. */
    Cell drawn(Drawn name);

    /** A technical name, such as the id of a texture. It shows with the mouse or the keyboard on the cell. */
    Cell detail(String technicalName);

    /** The menu asks for the cells in view in each build. */
    interface Drawn {
        /**
         * White with alpha, one pixel for each real pixel. scale: that of Canvas. room: the most real pixels in a line; more is cut off. Null
         * while there is no picture. Keep the images, because each new one is sent to the game.
         */
        Image draw(int scale, int room);
    }
}

// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.api;

import dev.albedo.settingsui.internal.page.RowData;

/** One line of a card or a list: a name and its controls. Settings that have no effect now are left out of the page. */
public interface Row {
    static Row of(Text name, Control... controls) { return new RowData(name, controls); }

    /** Without a name, such as a field and a button. */
    static Row of(String id, Control... controls) { return new RowData(null, controls).id(id); }

    /** Needed when two rows of a page have the same name, or the name comes from the player. Never from the number of the row. */
    Row id(String id);

    /** Before the name. */
    Row icon(Icon icon);

    /** What a click on the name does. */
    Row opens(Runnable open);

    /** The one that is in use, or whose settings stand beside the list. */
    Row chosen(boolean chosen);

    /** Rows below this one that the player can open and close, which the menu remembers. Their controls stand below those of this row. */
    Row inside(Row... rows);

    /** A technical name, such as the id of a sound, under the mouse. */
    Row detail(String technicalName);

    /** A quiet line of explanation below the name. */
    Row subtitle(Text line);

    /** A localized tooltip shown under the mouse. */
    Row tip(Text words);

    /** Locks this row's controls with a lock icon and an explanatory tooltip. */
    Row disabled(Text reason);

    /** Of something that is off or hidden. */
    Row quiet();

    /** Something is wrong with it, such as a file that is gone. */
    Row wrong();

    /** Slants the name. */
    Row italic();

    /** The name as a picture, such as that of a font in its own letters. */
    Row drawn(Drawn name);

    /** A larger line below the name, such as words in a font. */
    Row sample(Drawn line);

    /** The menu asks for the rows in view in each build. */
    interface Drawn {
        /**
         * White with alpha, one pixel for each real pixel; the menu colors it. size: that of the letters in real pixels. room: the most real
         * pixels in a line; more is cut off. Null while there is no picture. Keep the images, because each new one is sent to the game.
         */
        Image draw(int size, int room);
    }
}

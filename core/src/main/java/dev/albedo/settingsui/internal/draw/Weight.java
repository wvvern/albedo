// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.draw;

/** How bold and how large words are. */
public enum Weight {
    /** Most text. */
    TEXT(0, 14),
    /** Buttons and what is chosen. */
    STRONG(1, 14),
    /** The name of the page. */
    TITLE(2, 14),
    /** Hints. */
    SMALL(0, 12);

    /** Its place in the file of the letters. */
    final int font;
    final float size;

    Weight(int font, float size) {
        this.font = font;
        this.size = size;
    }
}

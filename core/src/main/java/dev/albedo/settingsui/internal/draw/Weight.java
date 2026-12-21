// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.draw;

public enum Weight {
    TEXT(0, 14, false),
    STRONG(1, 14, false),
    TITLE(2, 14, false),
    SMALL(0, 12, false),
    ITALIC(0, 14, true),
    STRONG_ITALIC(1, 14, true);

    final int font;
    final float size;
    final boolean italic;

    Weight(int font, float size, boolean italic) {
        this.font = font;
        this.size = size;
        this.italic = italic;
    }
}

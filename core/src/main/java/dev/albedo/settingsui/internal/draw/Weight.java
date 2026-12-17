// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.draw;

public enum Weight {
    TEXT(0, 14),
    STRONG(1, 14),
    TITLE(2, 14),
    SMALL(0, 12);

    final int font;
    final float size;

    Weight(int font, float size) {
        this.font = font;
        this.size = size;
    }
}

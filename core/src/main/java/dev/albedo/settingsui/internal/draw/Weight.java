// Synced from settings-ui (Apache-2.0).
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

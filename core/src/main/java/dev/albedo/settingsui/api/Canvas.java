// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.api;

/** Lengths are GUI units, halves allowed: an edge lands on the nearest real pixel. Colors are 0xAARRGGBB. */
public interface Canvas {
    /** The finest line: half a unit, or the whole real pixel below that. */
    float thin();

    /** Real pixels for each GUI unit, for an image with a pixel of its own for each of them. */
    int scale();

    /** A color of the theme. */
    int color(Role role);

    /** Covers [x0, x1) x [y0, y1). */
    void fill(float x0, float y0, float x1, float y1, int argb);

    /** The menu's own letters. Capitals start at y, the baseline is y + 7, the line is 9 high. Color codes of the game, bold and reset apply. */
    void text(String text, float x, float y, int argb);

    float textWidth(String text);

    /** The game's font, which a resource pack or a mod may have replaced: only for what shows the game's own text. */
    void gameText(String text, float x, float y, int argb, boolean shadow);

    float gameTextWidth(String text);

    /** Hard pixels. id: the place of the image on the page, so that its texture is used again. */
    void image(String id, Image image, float x, float y, float w, float h);

    /** Inside the clip around it. Each clip needs its unclip. */
    void clip(float x0, float y0, float x1, float y1);

    void unclip();

    /** The colors of the theme. raised, hover and line are see-through layers: never draw one over another. */
    enum Role { GROUND, RAISED, HOVER, LINE, TEXT, QUIET, ACCENT, ALERT, FILL, FILL_HOVER, ON_FILL }
}

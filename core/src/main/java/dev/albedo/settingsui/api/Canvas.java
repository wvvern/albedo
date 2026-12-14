// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.api;

/** Lengths are real pixels. Colors are 0xAARRGGBB. Behind it lies the dark ground of a preview. */
public interface Canvas {
    /** Real pixels for each unit of the menu: 1 in a small window, up to 2.5. The letters of the menu are 14 units high. */
    float scale();

    /** The size of the pixels that the boxes of the menu are made of, 2 in a small window. A box of a mod has lines and corners of these too. */
    int pixel();

    /** Covers [x, x + w) x [y, y + h). */
    void fill(int x, int y, int w, int h, int argb);

    /** With hard pixels. */
    default void image(Image image, int x, int y, int w, int h) { image(image, x, y, w, h, 0xFFFFFFFF); }

    /** argb: each pixel times this color. The cheap way to change a picture in each frame, because a new Image goes to the game first. */
    void image(Image image, int x, int y, int w, int h, int argb);

    /**
     * The game's font, which a resource pack or a mod may have replaced: only for what shows the game's own text. size: real pixels for each
     * pixel of the font.
     */
    void gameText(String text, int x, int y, int size, int argb, boolean shadow);

    /** In pixels of the font. */
    int gameTextWidth(String text);
}

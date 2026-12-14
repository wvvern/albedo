// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.port;

/**
 * Draws on the window, with real pixels from its top left corner. Textures have hard pixels, only GAME and SHARP have soft ones. Arrays that
 * came with a call do not change until the end of the frame.
 */
public interface Surface {
    /** The texture that blur makes. */
    String GAME = "game";
    /** The same picture as it was. Only where blur was told to. */
    String SHARP = "sharp";

    /** What the menu gets, in real pixels. */
    int width();

    int height();

    /** Real pixels for each GUI unit of the game. */
    int scale();

    /** Makes a texture, or sends a part of it. argb: all pixels, rows from the top. Nothing shows a pixel that was never sent. */
    void upload(String texture, int width, int height, int[] argb, int left, int top, int right, int bottom);

    /**
     * Makes the texture GAME, or makes it new: what the game has drawn in this frame, blurred, as large as the window. deviation: the standard
     * deviation of the curve in real pixels. Returns false where that is impossible. Then there is no such texture, and nothing to free. isSharp:
     * makes SHARP too, which goes with GAME, or with the first call without it.
     */
    boolean blur(float deviation, boolean isSharp);

    void free(String texture);

    /** Rectangles of one texture. at: left, top, right, bottom, then the same in the texture from 0 to 1. argb: one color for each. */
    void quads(String texture, float[] at, int[] argb, int count);

    /** The game's font, size: real pixels for each of its own. Only what is inside of left, top, right and bottom shows. */
    void text(String text, boolean shadow, int x, int y, int size, int argb, int left, int top, int right, int bottom);

    /** In pixels of the font. */
    int textWidth(String text);
}

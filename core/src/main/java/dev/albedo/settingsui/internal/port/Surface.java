// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.port;

/** What each Minecraft version must do to show the menu. Places are real pixels from the top left corner of the window. */
public interface Surface {
    int width();

    int height();

    /** Real pixels for each GUI unit of the game. */
    int scale();

    /** Makes a texture with hard pixels, or replaces the one with this name, which can have had another size. argb: rows from the top. */
    void upload(String texture, int width, int height, int[] argb);

    void free(String texture);

    /** Draws count rectangles in their order. Each has 8 numbers in at (x0, y0, x1, y1, then u0, v0, u1, v1 from 0 to 1) and one color. */
    void quads(String texture, float[] at, int[] argb, int count);

    /**
     * size: real pixels for each pixel of the font. unifont: the game's font of fine pixels for all languages, else its usual font, which can
     * have a shadow. Nothing outside of the clip changes.
     */
    void text(String text, boolean unifont, boolean shadow, int x, int y, int size, int argb, int left, int top, int right, int bottom);

    int textWidth(String text, boolean unifont);
}

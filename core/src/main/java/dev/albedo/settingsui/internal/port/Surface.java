// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.port;

public interface Surface {
    String GAME = "game";
    String SHARP = "sharp";

    int width();

    int height();

    int scale();

    void upload(String texture, int width, int height, int[] argb, int left, int top, int right, int bottom);

    boolean blur(float deviation, boolean isSharp);

    void free(String texture);

    void quads(String texture, float[] at, int[] argb, int count);

    void text(String text, boolean shadow, int x, int y, int size, int argb, int left, int top, int right, int bottom);

    int textWidth(String text);
}

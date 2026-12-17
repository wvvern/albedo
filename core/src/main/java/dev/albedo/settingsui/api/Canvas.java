// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.api;

public interface Canvas {
    float scale();

    int pixel();

    void fill(int x, int y, int width, int height, int argb);

    default void image(Image image, int x, int y, int width, int height) { image(image, x, y, width, height, 0xFFFFFFFF); }

    void image(Image image, int x, int y, int width, int height, int argb);

    void gameText(String text, int x, int y, int size, int argb, boolean shadow);

    int gameTextWidth(String text);
}

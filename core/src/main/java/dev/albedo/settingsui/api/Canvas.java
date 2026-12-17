// Synced from settings-ui (Apache-2.0).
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

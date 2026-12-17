// Synced from settings-ui (Apache-2.0).
package dev.albedo.settingsui.harness;

public interface MenuGame {
    Object view();

    String screen();

    void addGallery();

    void home();

    void open();

    void size(int width, int height, int scale);

    String controls();

    void openControls();

    void bind(String key);
}

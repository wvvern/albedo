// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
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

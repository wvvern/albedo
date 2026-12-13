// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.harness;

/** What the commands and the walk need from the game. */
public interface MenuGame {
    /** The menu of the open screen, also that of another mod, or null. */
    Object view();

    /** The class of the open screen, or "none". */
    String screen();

    /** Puts the example mod twice into the menu, as two mods. */
    void addGallery();

    /** Opens the home page as the shared key does. */
    void home();

    /** Opens the settings of the mod that joined last. */
    void open();

    /** Gives the menu a part of the window, in real pixels, and sets the scale of the game. 0: all of it. */
    void size(int width, int height, int scale);

    /** "Mod settings = F9, 1 entry" for the shared key as the controls of the game show it. */
    String controls();

    void openControls();

    /** As a player does it in the controls. key: an id such as "key.keyboard.k". */
    void bind(String key);
}

// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.api;

/** How the menu reads and changes the settings of a mod. */
public interface Settings<S> {
    /** The settings as they are. After a change that did not come through the store, such as an edit of the file, Undo starts again. */
    S now();

    /**
     * Takes new settings, so that now gives them. This comes with every move of a slider. When now gives others, because the file was edited in
     * the meantime, Undo starts again.
     */
    void show(S next);

    /** The player finished a change: the time to save it. False: it could not be saved. The menu then says so until it can. */
    boolean keep();

    /** The settings of this mod left the screen, for whatever reason. */
    default void left() {}
}

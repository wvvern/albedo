// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.api;

/** The open menu, for what a button of a page does. */
public interface Menu {
    /** Opens the page of a path. */
    void go(String... path);

    /** Starts the first field of the row with this id, or the field with this hint,
        with its text selected. Also right after go or an edit that adds it. */
    void edit(String id);

    /** Says something over the page for a moment, such as "Copied". */
    void say(Text text);

    /** The same with a button Undo, for something that was taken away. */
    void sayWithUndo(Text text);
}

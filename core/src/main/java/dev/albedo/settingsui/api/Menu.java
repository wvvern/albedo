// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.api;

/** The open menu, for what a button of a page does. */
public interface Menu {
    /** Opens the page of a path. */
    void go(String... path);

    /** Starts the row with this id on the open page: scrolls to it, gives it the keyboard, and lets the player type into it if it is a field. */
    void start(String rowId);

    /** Opens the fold with this id on the open page. */
    void unfold(String foldId);

    /** Says something in the bottom line for a moment, such as "Copied". */
    void say(Text text);
}

// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.api;

public interface Menu {
    void go(String... path);

    void edit(String id);

    void say(Text text);

    void sayWithUndo(Text text);

    /** Says an error or warning over the page for a moment, accented in red. */
    default void sayError(Text text) { say(text); }
}

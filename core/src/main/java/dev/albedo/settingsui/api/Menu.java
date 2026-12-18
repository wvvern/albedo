// Synced from settings-ui (Apache-2.0).
package dev.albedo.settingsui.api;

public interface Menu {
    void go(String... path);

    void edit(String id);

    void say(Text text);

    void sayWithUndo(Text text);

    /** Says an error or warning over the page for a moment, accented in red. */
    default void sayError(Text text) { say(text); }
}

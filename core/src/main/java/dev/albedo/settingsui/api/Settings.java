// Synced from settings-ui (Apache-2.0).
package dev.albedo.settingsui.api;

public interface Settings<S> {
    S now();

    void show(S next);

    boolean keep();

    default void left() {}
}

// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.api;

public interface Settings<S> {
    S now();

    void show(S next);

    boolean keep();

    default void left() {}
}

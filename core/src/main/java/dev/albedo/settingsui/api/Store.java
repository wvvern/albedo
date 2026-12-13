// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.api;

import dev.albedo.settingsui.internal.page.History;

import java.util.function.UnaryOperator;

/**
 * All settings of a mod as one value that never changes itself, and the steps that Undo takes back. Every change goes through here, also one
 * that a key of the mod makes. S needs equals.
 */
public interface Store<S> extends Value<S> {
    static <S> Store<S> of(Settings<S> settings) {
        return new History<>(settings);
    }

    /** Within one drag, one visit to a field or one row of arrow keys, all edits are one step. Outside of the menu each edit is a step. */
    @Override
    void edit(UnaryOperator<S> change);

    /** Returns false when there is nothing to take back. */
    boolean undo();

    boolean redo();
}

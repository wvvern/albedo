// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.api;

import dev.albedo.settingsui.internal.page.History;

import java.util.function.UnaryOperator;

public interface Store<S> extends Value<S> {
    static <S> Store<S> of(Settings<S> settings) {
        return new History<>(settings);
    }

    @Override
    void edit(UnaryOperator<S> change);
}

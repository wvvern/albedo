// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.api;

import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

public interface Value<T> {
    T get();

    void set(T value);

    default void edit(UnaryOperator<T> change) {
        set(change.apply(get()));
    }

    default T base() {
        return null;
    }

    default boolean isChanged() {
        return base() != null && !base().equals(get());
    }

    default void reset() {
        if (base() != null) set(base());
    }

    default <U> Value<U> part(Function<T, U> get, BiFunction<T, U, T> with) {
        Value<T> whole = this;
        return new Value<U>() {
            @Override
            public U get() {
                T now = whole.get();
                return now == null ? null : get.apply(now);
            }

            @Override
            public void set(U next) {
                whole.edit(now -> with.apply(now, next));
            }

            @Override
            public void edit(UnaryOperator<U> change) {
                whole.edit(now -> with.apply(now, change.apply(now == null ? null : get.apply(now))));
            }

            @Override
            public U base() {
                T base = whole.base();
                return base == null ? null : get.apply(base);
            }
        };
    }

    default Value<T> withBase(Supplier<T> base) {
        Value<T> value = this;
        return new Value<T>() {
            @Override public T get() { return value.get(); }

            @Override public void set(T next) { value.set(next); }

            @Override public void edit(UnaryOperator<T> change) { value.edit(change); }

            @Override public T base() { return base.get(); }
        };
    }

    static <T> Value<T> of(T first) {
        Objects.requireNonNull(first);
        return new Value<T>() {
            private T now = first;

            @Override public T get() { return now; }

            @Override public void set(T next) { now = next; }
        };
    }
}

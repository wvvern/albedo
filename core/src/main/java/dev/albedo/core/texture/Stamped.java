package dev.albedo.core.texture;

import java.util.function.Supplier;

final class Stamped<T> {
    private static final class Built<T> {
        final int stamp;
        final T value;

        Built(int stamp, T value) {
            this.stamp = stamp;
            this.value = value;
        }
    }

    private volatile Built<T> built;

    T get(int stamp, Supplier<T> build) {
        Built<T> b = built;
        if (b == null || b.stamp != stamp) {
            b = new Built<T>(stamp, build.get());
            built = b;
        }
        return b.value;
    }
}

package dev.albedo.core.menu;

import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * One picture of the menu. It is painted on another thread and kept until its key changes. The newest key is the next one, but a
 * picture that began is shown too, so that it follows a slider while that moves.
 *
 * @param <K> all that the picture depends on, with equals
 */
final class Picture<K, T> {
    interface Painter<K, T> {
        /**
         * @param newest the key that comes next, or still this one, for a painter that takes long and can stop
         * @return null to leave the picture as it was
         */
        T paint(K key, Supplier<K> newest);
    }

    private static final class Done<K, T> {
        final K key;
        final T picture;

        Done(K key, T picture) {
            this.key = key;
            this.picture = picture;
        }
    }

    private final Executor worker;
    private final Consumer<Throwable> errors;
    private final Painter<K, T> painter;
    private volatile K wish;
    private volatile Done<K, T> done;
    private boolean working;

    /** @param errors receives what goes wrong on the thread of the pictures */
    Picture(Executor worker, Consumer<Throwable> errors, Painter<K, T> painter) {
        this.worker = worker;
        this.errors = errors;
        this.painter = painter;
    }

    /** For the client thread. Until the picture of the key is ready this is the one before, or null when there is none. */
    T of(K key) {
        if (!key.equals(wish)) {
            wish = key;
            start();
        }
        return last();
    }

    T last() {
        Done<K, T> now = done;
        return now == null ? null : now.picture;
    }

    /** What {@link #last} shows, or null. */
    K lastKey() {
        Done<K, T> now = done;
        return now == null ? null : now.key;
    }

    private synchronized void start() {
        if (working) return;
        working = true;
        worker.execute(this::work);
    }

    private void work() {
        K mine = wish;
        try {
            T next = painter.paint(mine, () -> wish);
            if (next != null) done = new Done<K, T>(mine, next);
        } catch (RuntimeException | OutOfMemoryError | LinkageError e) { // the picture before stays, and nothing tries the same again
            errors.accept(e);
        } finally {
            synchronized (this) {
                working = false;
                if (wish != mine) start();
            }
        }
    }
}

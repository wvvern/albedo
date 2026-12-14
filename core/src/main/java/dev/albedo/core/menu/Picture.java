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

    /** Enough for the textures of a preview, and shorter than anybody sees. Tests give a busy computer longer. */
    static volatile int waitMs = 30;
    /** Of many pictures in a row, as from a slider, each gets only this part of the wait. */
    private static final int IN_ROW_PART = 4;
    private static final long IN_ROW_MS = 300, NANOS = 1_000_000;

    private final Executor worker;
    private final Consumer<Throwable> errors;
    private final Painter<K, T> painter;
    private volatile K wish;
    private volatile Done<K, T> done;
    /** Whether the last one that somebody waited for came too late. */
    private boolean isLate;
    private long asked;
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

    /**
     * As {@link #of}, but a picture that is ready within a moment is there at once, so that it shows in the same frame as the rest of the
     * page. When one comes too late, nobody waits for the next ones in a row, or a slider would stop the game at each step.
     */
    T soon(K key) {
        if (key.equals(wish)) return last(); // it got its moment already
        long now = System.nanoTime();
        boolean isInRow = now - asked < IN_ROW_MS * NANOS;
        long most = isInRow ? waitMs / IN_ROW_PART : waitMs, end = now + most * NANOS;
        asked = now;
        wish = key;
        start();
        if (isLate && isInRow) return last();
        synchronized (this) {
            try {
                for (long left = most; working && left > 0 && !key.equals(lastKey()); left = (end - System.nanoTime()) / NANOS) wait(left);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        isLate = !key.equals(lastKey());
        return last();
    }

    /** Frees the picture, so that the same key paints it again. */
    synchronized void forget() {
        wish = null;
        done = null;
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
            T next = mine == null ? null : painter.paint(mine, () -> wish);
            if (next != null) done = new Done<K, T>(mine, next);
        } catch (RuntimeException | OutOfMemoryError | LinkageError e) { // the picture before stays, and nothing tries the same again
            errors.accept(e);
        } finally {
            synchronized (this) {
                working = false;
                if (wish != mine) start();
                notifyAll();
            }
        }
    }
}

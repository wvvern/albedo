package dev.albedo.core.sky;

import dev.albedo.core.config.SkyDesign;
import dev.albedo.core.config.SkyRender;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public final class SkyBaker {
    private static final class Pool {
        static final int SIZE = Math.max(1, Runtime.getRuntime().availableProcessors() - 1);
        static final ExecutorService ROWS = executor("albedo-sky-rows", SIZE);
    }

    private final int width, height;
    private final Consumer<Throwable> errors;
    private final ExecutorService orchestrator = executor("albedo-sky-bake", 1);
    private final AtomicLong generation = new AtomicLong();
    private volatile SkyDesign requested;
    private volatile SkyRender requestedRender = SkyRender.SHARP;
    private volatile SkyImage image;
    private volatile long ended;

    public SkyBaker(int width, int height, Consumer<Throwable> errors) {
        this.width = width;
        this.height = height;
        this.errors = errors;
    }

    public synchronized void request(SkyDesign design, SkyRender render) {
        if (design == null) {
            requested = null;
            requestedRender = SkyRender.SHARP;
            generation.incrementAndGet();
            image = null;
            return;
        }
        if (design.equals(requested) && render == requestedRender) return;
        if (requested != null && design.baked().equals(requested.baked())) {
            requested = design;
            requestedRender = render;
            SkyImage last = image;
            if (last != null && last.design().baked().equals(design.baked())) image = last.with(design, render);
            return;
        }
        requested = design;
        requestedRender = render;
        long mine = generation.incrementAndGet();
        BooleanSupplier stale = () -> generation.get() != mine;
        orchestrator.execute(() -> {
            if (stale.getAsBoolean()) return;
            try {
                SkyImage done = bake(design, width, height, stale);
                if (done != null) publish(mine, done);
            } catch (RuntimeException | OutOfMemoryError e) {
                errors.accept(e);
            } finally {
                ended = mine;
            }
        });
    }

    public static SkyImage bake(SkyDesign design, int width, int height, BooleanSupplier stale) {
        return SkyGenerator.bake(design, width, height, parallel(stale));
    }

    public static SkyImage bakeAhead(SkyDesign design, int width, int height, BooleanSupplier stale, BooleanSupplier hurry) {
        return SkyGenerator.bake(design, width, height, (count, row) -> {
            for (int i = 0; i < count; i++) {
                if (stale.getAsBoolean()) return false;
                int from = i;
                if (hurry.getAsBoolean()) return parallel(stale).run(count - from, k -> row.accept(from + k));
                row.accept(i);
            }
            return true;
        });
    }

    private synchronized void publish(long mine, SkyImage done) {
        if (generation.get() != mine) return;
        SkyImage last = image;
        if (last != null) done.program().goOnFrom(last.program(), SkyClock.longSeconds());
        image = done.design().equals(requested) && done.render() == requestedRender ? done : done.with(requested, requestedRender);
    }

    public synchronized boolean waits() { return requested != null && image == null && ended != generation.get(); }

    public SkyImage image() {
        return image;
    }

    boolean current() {
        SkyImage i = image;
        return i != null && i.design().equals(requested) && i.render() == requestedRender;
    }

    private static SkyGenerator.Rows parallel(BooleanSupplier stale) {
        return (count, row) -> {
            AtomicInteger next = new AtomicInteger();
            AtomicReference<RuntimeException> failure = new AtomicReference<RuntimeException>();
            Runnable work = () -> {
                try {
                    for (int i = next.getAndIncrement(); i < count; i = next.getAndIncrement()) {
                        if (stale.getAsBoolean()) {
                            next.set(count);
                            return;
                        }
                        row.accept(i);
                    }
                } catch (RuntimeException e) {
                    failure.set(e);
                    next.set(count);
                }
            };
            int helpers = Math.min(Pool.SIZE, count / 8);
            CountDownLatch done = new CountDownLatch(helpers);
            for (int k = 0; k < helpers; k++) {
                Pool.ROWS.execute(() -> {
                    try {
                        work.run();
                    } finally {
                        done.countDown();
                    }
                });
            }
            work.run();
            try {
                done.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
            if (failure.get() != null) throw failure.get();
            return !stale.getAsBoolean();
        };
    }

    private static ExecutorService executor(String name, int threads) {
        AtomicInteger count = new AtomicInteger();
        ThreadPoolExecutor pool = new ThreadPoolExecutor(threads, threads, 30, TimeUnit.SECONDS, new LinkedBlockingQueue<Runnable>(), r -> {
            Thread t = new Thread(r, name + "-" + count.incrementAndGet());
            t.setDaemon(true);
            t.setPriority(Thread.MIN_PRIORITY);
            return t;
        });
        pool.allowCoreThreadTimeOut(true);
        return pool;
    }
}

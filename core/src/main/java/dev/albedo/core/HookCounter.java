package dev.albedo.core;

import java.util.concurrent.atomic.LongAdder;

/** Counts the runs of a hook that can miss its target with no error, so that the test harness can show a hook that never ran. */
public final class HookCounter {
    private final String name;
    private final LongAdder runs = new LongAdder();
    private final boolean counting;

    public HookCounter(String name) {
        this(name, DevMode.enabled());
    }

    public HookCounter(String name, boolean counting) {
        this.name = name;
        this.counting = counting;
    }

    /** Records one run of the hook, from any thread, when the game runs with the harness. */
    public void run() {
        if (counting) runs.increment();
    }

    public String name() {
        return name;
    }

    public long runs() {
        return runs.sum();
    }
}

package dev.albedo.core.dev;

import dev.albedo.core.DevHooks;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

/**
 * The runs of each hook by name, from any thread, from the start of the game: the reload at the start of 1.12.2 runs before the
 * core and {@link Harness} start.
 */
public final class HookRuns implements DevHooks {
    private static final Map<String, LongAdder> RUNS = new ConcurrentHashMap<String, LongAdder>();

    private HookRuns() {}

    /** Called reflectively by {@code DevMode} when the game starts: the hooks until {@link Harness#start}. */
    public static DevHooks early() {
        return new HookRuns();
    }

    @Override
    public void hookRan(String hook) {
        count(hook);
    }

    static void count(String hook) {
        RUNS.computeIfAbsent(hook, name -> new LongAdder()).increment();
    }

    /** The log line of the command "hooks": the runs of each hook in the order of names, with 0 for a hook that never ran. */
    static String line(List<String> names) {
        return line(names, RUNS);
    }

    static String line(List<String> names, Map<String, LongAdder> runs) {
        StringBuilder line = new StringBuilder("hooks:");
        for (String name : names) {
            LongAdder ran = runs.get(name);
            line.append(' ').append(name).append('=').append(ran == null ? 0 : ran.sum());
        }
        return line.toString();
    }
}

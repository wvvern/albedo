package dev.albedo.core.dev;

import dev.albedo.core.DevHooks;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

public final class HookRuns implements DevHooks {
    private static final Map<String, LongAdder> RUNS = new ConcurrentHashMap<String, LongAdder>();

    private HookRuns() {}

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

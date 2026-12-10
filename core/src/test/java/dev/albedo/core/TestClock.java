package dev.albedo.core;

import java.lang.reflect.Field;

/** Holds the sky clock of a test still through hooks of its own, as the harness does in a game. */
public final class TestClock {
    private TestClock() {}

    public static void hold(float seconds) {
        use(new DevHooks() {
            @Override public double skySeconds(double running) { return seconds; }
        });
    }

    /** Lets the clock run on its own again. */
    public static void run() {
        use(DevHooks.NONE);
    }

    private static void use(DevHooks hooks) {
        try {
            Field field = DevMode.class.getDeclaredField("hooks");
            field.setAccessible(true);
            field.set(null, hooks);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}

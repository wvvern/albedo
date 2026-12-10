package dev.albedo.core;

public final class TestClock {
    private TestClock() {}

    public static void hold(float seconds) {
        DevMode.setHooks(new DevHooks() {
            @Override public double skySeconds(double running) { return seconds; }
        });
    }

    public static void run() {
        DevMode.setHooks(DevHooks.NONE);
    }
}

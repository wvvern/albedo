package dev.albedo.core;

/** The release form of the test switch: always off. The test code is not in the jar. */
public final class DevMode {
    private DevMode() {}

    public static boolean enabled() {
        return false;
    }

    public static DevHooks hooks() {
        return DevHooks.NONE;
    }

    public static void hookRan(String hook) {}

    static void install(Albedo albedo) {}
}

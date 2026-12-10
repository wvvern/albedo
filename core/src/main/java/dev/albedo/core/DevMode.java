package dev.albedo.core;

import java.io.File;

/**
 * Loads the test harness when the game starts with {@code -Dalbedo.harness=<dir>}. The harness classes exist only in builds
 * made for it, so a release jar stays on {@link DevHooks#NONE} even with the property set.
 */
public final class DevMode {
    private static final String HARNESS_CLASS = "dev.albedo.core.dev.Harness";
    private static final String HOOK_RUNS_CLASS = "dev.albedo.core.dev.HookRuns";
    private static final String DIR = System.getProperty("albedo.harness", "").trim();
    private static final boolean ENABLED = !DIR.isEmpty();
    private static volatile DevHooks hooks = ENABLED ? harness(HOOK_RUNS_CLASS, "early") : DevHooks.NONE;

    private DevMode() {}

    public static boolean enabled() {
        return ENABLED;
    }

    public static DevHooks hooks() {
        return hooks;
    }

    /**
     * Counts one run of a hook that can miss its target with no error, so that the harness can show a hook that never ran;
     * a release game removes the call, also on the threads that build the chunks.
     */
    public static void hookRan(String hook) {
        if (ENABLED) hooks.hookRan(hook);
    }

    static void install(Albedo albedo) {
        if (!ENABLED) return;
        if (hooks == DevHooks.NONE) {
            albedo.platform().info("albedo.harness is set, but this build has no test harness");
            return;
        }
        hooks = harness(HARNESS_CLASS, "start", albedo, new File(DIR));
    }

    /** The result of a static method of a harness class, or {@link DevHooks#NONE} in a build without the harness. */
    private static DevHooks harness(String className, String method, Object... args) {
        Class<?>[] types = new Class<?>[args.length];
        for (int i = 0; i < args.length; i++) types[i] = args[i].getClass();
        try {
            return (DevHooks) Class.forName(className).getMethod(method, types).invoke(null, args);
        } catch (ClassNotFoundException e) {
            return DevHooks.NONE;
        } catch (ReflectiveOperationException | LinkageError e) {
            // Only a harness build gets here; a harness that cannot start fails the run at once, not at the timeout of the tool.
            throw new IllegalStateException("Cannot start the test harness", e);
        }
    }
}

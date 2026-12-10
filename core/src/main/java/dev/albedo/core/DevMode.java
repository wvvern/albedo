package dev.albedo.core;

import java.io.File;

/**
 * Loads the test harness when the game starts with {@code -Dalbedo.harness=<dir>}. The harness classes exist only in builds
 * made for it, so a release jar stays on {@link DevHooks#NONE} even with the property set.
 */
public final class DevMode {
    private static final String HARNESS_CLASS = "dev.albedo.core.dev.Harness";
    private static final String DIR = System.getProperty("albedo.harness", "").trim();
    private static final boolean ENABLED = !DIR.isEmpty();
    private static volatile DevHooks hooks = DevHooks.NONE;

    private DevMode() {}

    public static boolean enabled() {
        return ENABLED;
    }

    public static DevHooks hooks() {
        return hooks;
    }

    static void install(Albedo albedo) {
        if (!ENABLED) return;
        try {
            hooks = (DevHooks) Class.forName(HARNESS_CLASS).getMethod("start", Albedo.class, File.class).invoke(null, albedo, new File(DIR));
        } catch (ClassNotFoundException e) {
            albedo.platform().info("albedo.harness is set, but this build has no test harness");
        } catch (ReflectiveOperationException | LinkageError e) {
            // Only a harness build gets here; a harness that cannot start fails the run at once, not at the timeout of the tool.
            throw new IllegalStateException("Cannot start the test harness", e);
        }
    }
}

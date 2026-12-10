package dev.albedo.core;

/**
 * Loads the test harness when the game starts with {@code -Dalbedo.harness=<dir>}. The harness classes exist only in builds
 * made for it, so a release jar stays on {@link DevHooks#NONE} even with the property set.
 */
public final class DevMode {
    private static final String HARNESS_CLASS = "dev.albedo.core.dev.Harness";
    private static final boolean ENABLED = !System.getProperty("albedo.harness", "").trim().isEmpty();
    private static volatile DevHooks hooks = DevHooks.NONE;

    private DevMode() {}

    public static boolean enabled() {
        return ENABLED;
    }

    public static DevHooks hooks() {
        return hooks;
    }

    static DevHooks install(Albedo albedo) {
        if (!ENABLED) return hooks;
        try {
            hooks = (DevHooks) Class.forName(HARNESS_CLASS).getMethod("start", Albedo.class).invoke(null, albedo);
        } catch (ClassNotFoundException e) {
            albedo.platform().info("albedo.harness is set, but this build has no test harness");
        } catch (ReflectiveOperationException e) {
            albedo.platform().warn("Cannot start the test harness", e);
        }
        return hooks;
    }
}

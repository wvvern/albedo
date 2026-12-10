package dev.albedo.core;

import dev.albedo.core.dev.Harness;
import dev.albedo.core.dev.HookRuns;

import java.io.File;

public final class DevMode {
    private static final String DIR = System.getProperty("albedo.harness", "").trim();
    private static final boolean ENABLED = !DIR.isEmpty();
    private static volatile DevHooks hooks = ENABLED ? HookRuns.early() : DevHooks.NONE;

    private DevMode() {}

    public static boolean enabled() {
        return ENABLED;
    }

    public static DevHooks hooks() {
        return hooks;
    }

    public static void hookRan(String hook) {
        if (ENABLED) hooks.hookRan(hook);
    }

    static void install(Albedo albedo) {
        if (ENABLED) hooks = Harness.start(albedo, new File(DIR));
    }

    static void setHooks(DevHooks value) {
        hooks = value;
    }
}

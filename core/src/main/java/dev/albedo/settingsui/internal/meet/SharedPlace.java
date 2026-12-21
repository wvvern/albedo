// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.meet;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// Holds the cross-mod registry map supplied by the loader (Fabric ObjectShare, Mixin blackboard, or Launch.blackboard).
public final class SharedPlace {
    public static final String KEY = "settingsui:" + Family.NAME;
    private static final Map<Object, Object> LOCAL = new ConcurrentHashMap<>();
    private static volatile Map<Object, Object> store;

    private SharedPlace() {}

    public static void use(Map<Object, Object> shared) {
        store = shared;
    }

    public static Map<Object, Object> mods() {
        Map<Object, Object> shared = store;
        return shared != null ? shared : LOCAL;
    }
}

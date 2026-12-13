// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.meet;

import dev.albedo.settingsui.api.InstalledMod;
import dev.albedo.settingsui.api.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The installed mods of the family. The contract between copies of different versions is the map that entry() makes: only types of the JDK, no
 * key ever changes, and what another mod put there can be missing, of a wrong type, or throw.
 */
public final class Meeting {
    /** 10203 is version 1.2.3. */
    static final int VERSION = 100;

    public final class Mod {
        public final String id, name;

        private Mod(String id, String name) {
            this.id = id;
            this.name = name;
        }

        /** Null when the mod cannot tell; its row then has no switch. */
        public Boolean isOn() {
            BooleanSupplier on = part(id, "on", BooleanSupplier.class);
            if (on == null || part(id, "turn", Consumer.class) == null) return null;
            return call(id, "on", on::getAsBoolean);
        }

        /** Returns false when the mod failed. */
        @SuppressWarnings("unchecked")
        public boolean turn(boolean on) {
            return run(id, "turn", () -> part(id, "turn", Consumer.class).accept(on));
        }

        /** Shows the settings of the mod. back leads to the screen before. */
        @SuppressWarnings("unchecked")
        public boolean open(Runnable back) {
            return run(id, "open", () -> part(id, "open", Consumer.class).accept(back));
        }
    }

    private final Map<Object, Object> place;
    private final BiConsumer<String, Throwable> log;
    private final Set<String> logged = new HashSet<>();

    /** place: the map that all copies share. */
    public Meeting(Map<Object, Object> place, BiConsumer<String, Throwable> log) {
        this.place = place;
        this.log = log;
    }

    public static Meeting create(BiConsumer<String, Throwable> log) {
        try {
            return new Meeting(SharedPlace.mods(), log);
        } catch (Throwable noPlace) {
            log.accept("The settings menu cannot find other mods", noPlace);
            return new Meeting(new ConcurrentHashMap<>(), log);
        }
    }

    /** open: shows the settings of this mod, with the way back. home: shows the home page. */
    public void add(InstalledMod mod, Consumer<Runnable> open, Runnable home) {
        Map<String, Object> entry = new HashMap<>();
        entry.put("version", VERSION);
        entry.put("name", (Supplier<String>) () -> mod.name().get());
        entry.put("open", open);
        entry.put("on", (BooleanSupplier) mod::isOn);
        entry.put("turn", (Consumer<Boolean>) mod::turn);
        entry.put("home", home);
        entry.put("keys", (Supplier<Map<String, String>>) () -> words(mod.keys()));
        place.put(mod.id(), Collections.unmodifiableMap(entry));
    }

    private static Map<String, String> words(Map<Text, String> keys) {
        Map<String, String> words = new LinkedHashMap<>();
        keys.forEach((use, key) -> words.put(use.get(), key));
        return words;
    }

    /** Ordered by id. */
    public List<Mod> mods() {
        List<Mod> mods = new ArrayList<>();
        for (String id : ids()) {
            Supplier<?> name = part(id, "name", Supplier.class);
            if (name == null || part(id, "open", Consumer.class) == null) continue;
            Object text = call(id, "name", name::get);
            if (text instanceof String && !((String) text).isEmpty()) mods.add(new Mod(id, (String) text));
        }
        return mods;
    }

    /** What the mods of the family do with this key. */
    public List<String> usesOf(String key) {
        List<String> uses = new ArrayList<>();
        for (String id : ids()) {
            Supplier<?> keys = part(id, "keys", Supplier.class);
            Object map = keys == null ? null : call(id, "keys", keys::get);
            if (!(map instanceof Map)) continue;
            run(id, "keys", () -> {
                for (Map.Entry<?, ?> use : ((Map<?, ?>) map).entrySet()) {
                    if (key.equals(use.getValue()) && use.getKey() instanceof String) uses.add((String) use.getKey());
                }
            });
        }
        return uses;
    }

    /** Every copy comes to the same order, so the same one draws the page for all. */
    public void openHome() {
        List<String> homes = new ArrayList<>();
        for (String id : ids()) if (part(id, "home", Runnable.class) != null) homes.add(id);
        homes.sort((a, b) -> Integer.compare(version(b), version(a)));
        for (String id : homes) if (run(id, "home", part(id, "home", Runnable.class))) return;
    }

    private int version(String id) {
        Integer version = part(id, "version", Integer.class);
        return version == null ? 0 : version;
    }

    private Set<String> ids() {
        Set<String> ids = new TreeSet<>();
        for (Object id : place.keySet()) if (id instanceof String) ids.add((String) id);
        return ids;
    }

    private <T> T part(String id, String key, Class<T> type) {
        Object entry = place.get(id);
        Object part = entry instanceof Map ? ((Map<?, ?>) entry).get(key) : null;
        return type.isInstance(part) ? type.cast(part) : null;
    }

    private boolean run(String id, String key, Runnable action) {
        return call(id, key, () -> {
            action.run();
            return true;
        }) != null;
    }

    /** Catches an Error too: a mod for another version of the game throws NoSuchMethodError. */
    private <T> T call(String id, String key, Supplier<T> action) {
        try {
            return action.get();
        } catch (Throwable broken) {
            if (logged.add(id + " " + key)) log.accept("The mod " + id + " failed in \"" + key + "\" of the settings menu", broken);
            return null;
        }
    }
}

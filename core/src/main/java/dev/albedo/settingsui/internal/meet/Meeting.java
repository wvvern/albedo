// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.meet;

import dev.albedo.settingsui.api.Icon;
import dev.albedo.settingsui.api.InstalledMod;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.internal.text.JarFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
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

// Cross-mod contract: entry() maps use only JDK types and stable keys; foreign entries may be missing, mistyped, or throw.
public final class Meeting {
    static final int VERSION = 200;

    public final class Mod {
        public final String id, name;
        public final Icon icon;

        private Mod(String id, String name) {
            this.id = id;
            this.name = name;
            this.icon = iconOf(part(id, "icon", String.class));
        }

        public byte[] picture() {
            Supplier<?> picture = part(id, "picture", Supplier.class);
            Object file = picture == null ? null : call(id, "picture", picture::get);
            return file instanceof byte[] ? (byte[]) file : null;
        }

        public Boolean isOn() {
            BooleanSupplier on = part(id, "on", BooleanSupplier.class);
            if (on == null || part(id, "turn", Consumer.class) == null) return null;
            return call(id, "on", on::getAsBoolean);
        }

        @SuppressWarnings("unchecked")
        public boolean turn(boolean on) {
            Consumer<Boolean> action = part(id, "turn", Consumer.class);
            return action != null && run(id, "turn", () -> action.accept(on));
        }

        @SuppressWarnings("unchecked")
        public boolean open(Runnable back) {
            Consumer<Runnable> action = part(id, "open", Consumer.class);
            return action != null && run(id, "open", () -> action.accept(back));
        }
    }

    private final Map<Object, Object> place;
    private final BiConsumer<String, Throwable> log;
    private final Set<String> logged = ConcurrentHashMap.newKeySet();

    public Meeting(Map<Object, Object> place, BiConsumer<String, Throwable> log) {
        this.place = place;
        this.log = log;
    }

    public static Meeting create(BiConsumer<String, Throwable> log) {
        try {
            return new Meeting(SharedPlace.mods(), log);
        } catch (Throwable noPlace) {
            log.accept("Failed to discover other mods for settings menu", noPlace);
            return new Meeting(new ConcurrentHashMap<>(), log);
        }
    }

    public void add(InstalledMod mod, Consumer<Runnable> open, Runnable home, BooleanSupplier shows, Supplier<Runnable> origin) {
        Map<String, Object> entry = new HashMap<>();
        entry.put("version", VERSION);
        entry.put("name", (Supplier<String>) () -> mod.name().get());
        entry.put("icon", mod.icon().name());
        entry.put("picture", (Supplier<byte[]>) () -> pictureOf(mod));
        entry.put("open", open);
        entry.put("on", (BooleanSupplier) mod::isOn);
        entry.put("turn", (Consumer<Boolean>) mod::turn);
        entry.put("home", home);
        entry.put("shows", shows);
        entry.put("origin", origin);
        entry.put("keys", (Supplier<Map<String, String>>) () -> words(mod.keys()));
        place.put(mod.id(), Collections.unmodifiableMap(entry));
    }

    private static byte[] pictureOf(InstalledMod mod) {
        try {
            return JarFile.read(mod.getClass(), mod.picture());
        } catch (IOException broken) {
            throw new UncheckedIOException(broken);
        }
    }

    private static Icon iconOf(String name) {
        for (Icon icon : Icon.values()) if (icon.name().equals(name)) return icon;
        return Icon.SLIDERS;
    }

    private static Map<String, String> words(Map<Text, String> keys) {
        Map<String, String> words = new LinkedHashMap<>();
        keys.forEach((use, key) -> words.put(use.get(), key));
        return words;
    }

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

    public List<String> usesOf(String key) {
        if (key == null) return Collections.emptyList();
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

    public void openHome() {
        List<String> homes = new ArrayList<>();
        for (String id : ids()) if (part(id, "home", Runnable.class) != null) homes.add(id);
        homes.sort((a, b) -> Integer.compare(version(b), version(a)));
        for (String id : homes) {
            Runnable action = part(id, "home", Runnable.class);
            if (action != null && run(id, "home", action)) return;
        }
    }

    public boolean isShown() { return shown() != null; }

    private String shown() {
        for (String id : ids()) {
            BooleanSupplier shows = part(id, "shows", BooleanSupplier.class);
            if (shows != null && Boolean.TRUE.equals(call(id, "shows", shows::getAsBoolean))) return id;
        }
        return null;
    }

    public Runnable origin() {
        String id = shown();
        Supplier<?> origin = id == null ? null : part(id, "origin", Supplier.class);
        Object to = origin == null ? null : call(id, "origin", origin::get);
        return to instanceof Runnable ? (Runnable) to : null;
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

    // Catch Error too: incompatible foreign mods can throw LinkageError/NoSuchMethodError.
    private <T> T call(String id, String key, Supplier<T> action) {
        try {
            return action.get();
        } catch (Throwable broken) {
            if (logged.add(id + " " + key)) log.accept("Mod " + id + " failed in settings menu callback \"" + key + "\"", broken);
            return null;
        }
    }
}

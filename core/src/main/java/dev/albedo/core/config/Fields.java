package dev.albedo.core.config;

import dev.albedo.core.Colors;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Reads one JSON object of the config, where a key or value that this version does not understand is no error: it is
 * reported with its place, the caller gets the default, and {@link #kept} keeps it for the next save. A JSON null counts
 * as a missing key.
 */
final class Fields {
    private final String where;
    private final Map<String, Object> map;
    private final Consumer<String> report;
    /** Each with the setting whose change ends it. */
    private final Map<String, String> unknown = new LinkedHashMap<String, String>();
    private final Set<String> refused = new LinkedHashSet<String>();
    private final Map<String, Fields> objects = new LinkedHashMap<String, Fields>();

    /** @param where the place of the object in the file, or "" for the whole file */
    Fields(String where, Map<String, Object> map, Consumer<String> report) {
        this.where = where;
        this.map = map;
        this.report = report;
    }

    String place(String key) { return where.isEmpty() ? key : where + "." + key; }

    Set<String> keys() { return map.keySet(); }

    boolean has(String key) { return get(key) != null; }

    /** The value as the file has it, or null if it is missing or not understood. */
    Object get(String key) { return unknown.containsKey(key) || refused.contains(key) ? null : map.get(key); }

    boolean refused(String key) { return refused.contains(key); }

    void only(List<String> known) {
        for (String key : map.keySet()) if (!known.contains(key)) unknown(key, known);
    }

    void unknown(String key, Collection<String> known) {
        unknown.put(key, key);
        report.accept((where.isEmpty() ? "root" : where) + ": unknown setting '" + key + "'. Use one of " + known);
    }

    /** Keeps a known key that has no meaning beside the value of {@code other} until that changes, with no report for a null {@code problem}. */
    void keepWith(String other, String key, String problem) {
        if (!has(key)) return;
        unknown.put(key, other);
        if (problem != null) report(key, problem);
    }

    /** Keeps the value of a known key, or that it is missing, until the player changes the setting, with no report for a null {@code problem}. */
    void refuse(String key, String problem) {
        refused.add(key);
        objects.remove(key);
        if (problem != null) report(key, problem);
    }

    void report(String key, String problem) { report.accept(place(key) + ": " + problem); }

    /** The object at {@code key}, or null when there is none. */
    Fields object(String key) { return object(key, key); }

    /** @param written the spelling of the key that the encoder uses */
    @SuppressWarnings("unchecked")
    Fields object(String key, String written) {
        Object o = get(key);
        if (o == null) return null;
        if (!(o instanceof Map)) {
            refuse(key, "use a JSON object");
            return null;
        }
        Fields f = new Fields(place(key), (Map<String, Object>) o, report);
        objects.put(written, f);
        return f;
    }

    /** The objects in the list at {@code key}, which each keep their own values; the list itself is kept if an element is no object. */
    @SuppressWarnings("unchecked")
    List<Fields> list(String key) {
        List<Fields> out = new ArrayList<Fields>();
        Object o = get(key);
        if (o == null) return out;
        if (!(o instanceof List)) {
            refuse(key, "use a list");
            return out;
        }
        int i = 0;
        for (Object e : (List<?>) o) {
            String at = key + "[" + i++ + "]";
            if (e instanceof Map) out.add(new Fields(place(at), (Map<String, Object>) e, report));
            else refuse(key, "use a list of JSON objects");
        }
        return out;
    }

    private <T> T read(String key, T def, Function<Object, T> parse) {
        if (!has(key)) return def;
        try {
            return parse.apply(get(key));
        } catch (IllegalArgumentException e) {
            refuse(key, e.getMessage());
            return def;
        }
    }

    boolean bool(String key, boolean def) {
        return read(key, def, o -> {
            if (!(o instanceof Boolean)) throw new IllegalArgumentException("use true or false");
            return (Boolean) o;
        });
    }

    int number(String key, int min, int max, int def) {
        return read(key, def, o -> {
            double v = o instanceof Number ? ((Number) o).doubleValue() : Double.NaN;
            if (v != Math.rint(v) || v < min || v > max) {
                throw new IllegalArgumentException("use a whole number from " + min + " to " + max);
            }
            return (int) v;
        });
    }

    String string(String key, String def) {
        return read(key, def, o -> {
            if (!(o instanceof String)) throw new IllegalArgumentException("use a string");
            return (String) o;
        });
    }

    int color(String key, int def) {
        return read(key, def, o -> {
            try {
                return Colors.parse((String) o);
            } catch (IllegalArgumentException | ClassCastException e) {
                throw new IllegalArgumentException("use a color such as \"#FF8000\"", e);
            }
        });
    }

    <E extends Enum<E> & FileKey> E choice(String key, E def) {
        return choice(key, def, Arrays.asList(def.getDeclaringClass().getEnumConstants()));
    }

    <E extends FileKey> E choice(String key, E def, Collection<E> allowed) {
        return read(key, def, o -> {
            for (E e : allowed) if (o instanceof String && e.key().equalsIgnoreCase(((String) o).trim())) return e;
            throw new IllegalArgumentException("use one of " + keys(allowed));
        });
    }

    static List<String> keys(Collection<? extends FileKey> values) {
        List<String> out = new ArrayList<String>();
        for (FileKey v : values) out.add(v.key());
        return out;
    }

    boolean keepsNothing() {
        for (Fields f : objects.values()) if (!f.keepsNothing()) return false;
        return unknown.isEmpty() && refused.isEmpty();
    }

    /** @param now what the encoder writes for the object as it was read */
    Kept kept(Map<String, Object> now) {
        Kept.Builder out = new Kept.Builder(now);
        for (Map.Entry<String, String> e : unknown.entrySet()) out.unknown(e.getKey(), map.get(e.getKey()), e.getValue());
        for (String key : refused) out.refused(key, map.containsKey(key) ? map.get(key) : Kept.ABSENT);
        for (Map.Entry<String, Fields> e : objects.entrySet()) out.object(e.getKey(), e.getValue().kept(Kept.child(now, e.getKey())));
        return out.build();
    }

    /** Keeps each key of an object that is not understood as a whole, and that the others are missing. */
    Kept keptWhole(Map<String, Object> now) {
        Set<String> all = new LinkedHashSet<String>(map.keySet());
        all.addAll(now.keySet());
        Kept.Builder out = new Kept.Builder(now);
        for (String key : all) out.refused(key, map.containsKey(key) ? map.get(key) : Kept.ABSENT);
        return out.build();
    }
}

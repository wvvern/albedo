package dev.albedo.core.config;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * What a JSON object of the config file holds that this version does not understand, as an immutable tree that goes with
 * the object through each change and back into the file. It never counts in {@code equals}, because it changes nothing
 * that the game shows.
 */
final class Kept {
    static final Kept NONE = new Kept(Collections.<String, Value>emptyMap(), Collections.<String, Kept>emptyMap());
    /** In place of the value of a key that the file does not have and the encoder would add. */
    static final Object ABSENT = new Object();

    private static final class Value {
        final Object value;
        /** The setting whose change by the player ends the value: mostly its own key. */
        final String watched;
        /** What the encoder wrote for {@link #watched} when the file was read, or null for nothing. */
        final Object standIn;
        final boolean known;

        Value(Object value, String watched, Object standIn, boolean known) {
            this.value = value;
            this.watched = watched;
            this.standIn = standIn;
            this.known = known;
        }

        boolean stays(Map<String, Object> now) { return Objects.equals(now.get(watched), standIn); }
    }

    static final class Builder {
        private final Map<String, Object> now;
        private final Map<String, Value> values = new LinkedHashMap<String, Value>();
        private final Map<String, Kept> objects = new LinkedHashMap<String, Kept>();

        /** @param now what the encoder writes for the object as it was read */
        Builder(Map<String, Object> now) {
            this.now = now;
        }

        void unknown(String key, Object value, String watched) { values.put(key, new Value(value, watched, now.get(watched), false)); }

        void refused(String key, Object value) { values.put(key, new Value(value, key, now.get(key), true)); }

        void object(String key, Kept kept) { if (!kept.isEmpty()) objects.put(key, kept); }

        Kept build() { return values.isEmpty() && objects.isEmpty() ? NONE : new Kept(values, objects); }
    }

    private final Map<String, Value> values;
    private final Map<String, Kept> objects;

    private Kept(Map<String, Value> values, Map<String, Kept> objects) {
        this.values = values;
        this.objects = objects;
    }

    boolean isEmpty() { return this == NONE; }

    Object get(String key) {
        Value v = values.get(key);
        return v == null ? null : v.value;
    }

    /** The keys of all single values. */
    Set<String> keys() { return values.keySet(); }

    /** What the object at {@code key} keeps. */
    Kept in(String key) {
        Kept k = objects.get(key);
        return k == null ? NONE : k;
    }

    /** Adds the kept values to {@code now}, the output of the encoder, except where the player changed the setting. */
    void addTo(Map<String, Object> now) {
        Map<String, Object> before = new HashMap<String, Object>(now);
        for (Map.Entry<String, Value> e : values.entrySet()) {
            if (!e.getValue().stays(before)) continue;
            if (e.getValue().value == ABSENT) now.remove(e.getKey());
            else now.put(e.getKey(), e.getValue().value);
        }
        for (Map.Entry<String, Kept> e : objects.entrySet()) {
            Map<String, Object> child = child(now, e.getKey());
            e.getValue().addTo(child);
            if (!child.isEmpty()) now.put(e.getKey(), child);
        }
    }

    /** The values that {@link #addTo} adds to {@code now}, so that a setting that the player changes back does not bring an old value back. */
    Kept after(Map<String, Object> now) {
        if (isEmpty()) return this;
        Builder out = new Builder(now);
        for (Map.Entry<String, Value> e : values.entrySet()) {
            if (e.getValue().stays(now)) out.values.put(e.getKey(), e.getValue());
        }
        for (Map.Entry<String, Kept> e : objects.entrySet()) out.object(e.getKey(), e.getValue().after(child(now, e.getKey())));
        return out.build();
    }

    /** Leaves out the known settings {@code keys} and all that their objects hold, for a file where they have no meaning. */
    Kept without(Collection<String> keys) {
        Builder out = new Builder(Collections.<String, Object>emptyMap());
        for (Map.Entry<String, Value> e : values.entrySet()) {
            if (!e.getValue().known || !keys.contains(e.getKey())) out.values.put(e.getKey(), e.getValue());
        }
        out.objects.putAll(objects);
        out.objects.keySet().removeAll(keys);
        return out.build();
    }

    /** With {@code object} in place of what the object at {@code key} keeps. */
    Kept with(String key, Kept object) {
        Builder out = new Builder(Collections.<String, Object>emptyMap());
        out.values.putAll(values);
        out.objects.putAll(objects);
        out.objects.remove(key);
        out.object(key, object);
        return out.build();
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> child(Map<String, Object> map, String key) {
        Object o = map.get(key);
        return o instanceof Map ? (Map<String, Object>) o : new LinkedHashMap<String, Object>();
    }
}

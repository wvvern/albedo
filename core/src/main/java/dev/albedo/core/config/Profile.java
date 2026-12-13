package dev.albedo.core.config;

import dev.albedo.core.Category;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/** An immutable named look: settings for each category plus world-wide {@link Toggle}s. */
public final class Profile {
    private final String name;
    private final Map<Category, CategorySettings> categories;
    private final Set<Toggle> on;
    private final Kept kept;

    public Profile(String name, Map<Category, CategorySettings> categories, Set<Toggle> on) {
        this(name, categories, on, Kept.NONE);
    }

    private Profile(String name, Map<Category, CategorySettings> categories, Set<Toggle> on, Kept kept) {
        this.name = name;
        EnumMap<Category, CategorySettings> copy = new EnumMap<Category, CategorySettings>(Category.class);
        for (Map.Entry<Category, CategorySettings> e : categories.entrySet()) {
            if (!e.getValue().equals(CategorySettings.UNTOUCHED)) copy.put(e.getKey(), e.getValue());
        }
        this.categories = Collections.unmodifiableMap(copy);
        this.on = Collections.unmodifiableSet(on.isEmpty() ? EnumSet.noneOf(Toggle.class) : EnumSet.copyOf(on));
        this.kept = kept;
    }

    public static Set<Toggle> defaultToggles() {
        Set<Toggle> s = EnumSet.noneOf(Toggle.class);
        for (Toggle t : Toggle.values()) if (t.defaultOn) s.add(t);
        return s;
    }

    public String name() { return name; }

    public CategorySettings get(Category c) {
        CategorySettings s = categories.get(c);
        return s == null ? CategorySettings.UNTOUCHED : s;
    }

    /** Only the categories that change something. */
    public Map<Category, CategorySettings> configured() { return categories; }

    public boolean is(Toggle t) { return on.contains(t); }

    public Profile with(Category c, CategorySettings s) {
        EnumMap<Category, CategorySettings> next = new EnumMap<Category, CategorySettings>(Category.class);
        next.putAll(categories);
        next.put(c, s);
        return new Profile(name, next, on, kept);
    }

    public Profile with(Toggle t, boolean value) {
        Set<Toggle> next = EnumSet.noneOf(Toggle.class);
        next.addAll(on);
        if (value) next.add(t); else next.remove(t);
        return new Profile(name, categories, next, kept);
    }

    public Profile renamed(String newName) { return new Profile(newName, categories, on, kept); }

    Kept kept() { return kept; }

    Profile withKept(Kept k) { return new Profile(name, categories, on, k); }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof Profile)) return false;
        Profile p = (Profile) o;
        return p.name.equals(name) && p.on.equals(on) && p.categories.equals(categories);
    }

    @Override
    public int hashCode() { return name.hashCode() * 31 + categories.hashCode(); }
}

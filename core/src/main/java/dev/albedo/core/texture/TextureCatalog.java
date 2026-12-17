package dev.albedo.core.texture;

import dev.albedo.core.Category;

import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;

final class TextureCatalog {
    private static final Category[] BIT_CATEGORIES = {Category.BLOCKS, Category.FLUIDS, Category.ITEMS};

    private final Map<TextureKey, Integer> keyCounts = new HashMap<TextureKey, Integer>();
    private final AtomicInteger version = new AtomicInteger();
    private final Stamped<Map<Category, Map<String, Integer>>> views = new Stamped<Map<Category, Map<String, Integer>>>();
    private final Stamped<Map<String, Integer>> itemBits = new Stamped<Map<String, Integer>>();
    private final Stamped<Map<String, Integer>> particles = new Stamped<Map<String, Integer>>();

    void replace(TextureStore.Entry before, TextureStore.Entry next) {
        boolean keysChanged = count(next, 1);
        if (before != null) keysChanged |= count(before, -1);
        // Many downloaded skins share one key, so a new skin changes the catalog only when it adds the key.
        boolean newColors = !next.downloaded && (before == null || !before.averages.equals(next.averages));
        if (keysChanged || newColors) version.incrementAndGet();
    }

    void remove(TextureStore.Entry e) {
        if (count(e, -1) || !e.downloaded) version.incrementAndGet();
    }

    private boolean count(TextureStore.Entry e, int delta) {
        boolean changed = false;
        for (TextureKey k : e.averages.keySet()) {
            Integer before = keyCounts.get(k);
            int now = (before == null ? 0 : before) + delta;
            if (now <= 0) keyCounts.remove(k);
            else keyCounts.put(k, now);
            changed |= before == null || now <= 0;
        }
        return changed;
    }

    Map<String, Integer> itemBits(Map<String, TextureStore.Entry> entries) {
        return itemBits.get(version.get(), () -> {
            Map<String, Integer> out = new TreeMap<String, Integer>();
            for (Category c : BIT_CATEGORIES) own(c, entries).forEach(out::putIfAbsent);
            out.keySet().removeAll(own(Category.PARTICLES, entries).keySet());
            return Collections.unmodifiableMap(out);
        });
    }

    Map<String, Integer> view(Category category, Map<String, TextureStore.Entry> entries) {
        if (category != Category.PARTICLES) return own(category, entries);
        return particles.get(version.get(), () -> {
            Map<String, Integer> out = new LinkedHashMap<String, Integer>(own(category, entries));
            out.putAll(itemBits(entries));
            return Collections.unmodifiableMap(out);
        });
    }

    private Map<String, Integer> own(Category category, Map<String, TextureStore.Entry> entries) {
        Map<Category, Map<String, Integer>> byCategory =
            views.get(version.get(), () -> new EnumMap<Category, Map<String, Integer>>(Category.class));
        Map<String, Integer> view = byCategory.get(category);
        if (view == null) {
            Map<String, Integer> out = new TreeMap<String, Integer>();
            // In name order, so that of the textures with one id the first name (the vanilla one) gives the color.
            for (TextureStore.Entry e : new TreeMap<String, TextureStore.Entry>(entries).values()) {
                e.averages.forEach((k, color) -> {
                    if (k.category() == category) out.putIfAbsent(k.id(), color);
                });
            }
            view = Collections.unmodifiableMap(out);
            byCategory.put(category, view);
        }
        return view;
    }
}

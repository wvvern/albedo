package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.PixelBuffer;
import dev.albedo.core.Policy;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.Chroma;
import dev.albedo.core.config.Profile;
import dev.albedo.core.texture.TextureKey;
import dev.albedo.core.texture.Thumbnail;
import dev.albedo.core.texture.Thumbnails;
import dev.albedo.settingsui.api.Image;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** The small pictures of textures beside words, which stand still and are painted again only when the look of their texture changes. */
final class Icons {
    private static final int MOST = 4000;
    /** An exception can have thousands of textures. */
    private static final int MOST_COMPARED = 200;
    /** The part of a whole player or mob that fits a square. */
    private static final int FACE = 12;

    private static final class Entry {
        Appearance look;
        int stamp;
        boolean plain;
        volatile Image image;
    }

    private static final class Choice {
        volatile List<String> ids = Collections.emptyList();
    }

    private final Supplier<Profile> now;
    private final Thumbnails textures;
    private final Executor worker;
    private final Consumer<Throwable> errors;
    private final Map<TextureKey, Entry> entries = new HashMap<TextureKey, Entry>();
    /** By the list itself, which stays the same one while the exception has the same textures. */
    private final Map<List<String>, Choice> choices = new IdentityHashMap<List<String>, Choice>();
    private int choicesOf;
    private Profile profile;
    private Policy policy;

    Icons(Supplier<Profile> now, Thumbnails textures, Executor worker, Consumer<Throwable> errors) {
        this.now = now;
        this.textures = textures;
        this.worker = worker;
        this.errors = errors;
    }

    /** The textures that show most, in the order that they have. The list is empty until they are known. */
    List<String> fullest(Category c, List<String> ids, int most) {
        int stamp = textures.stamp();
        if (stamp != choicesOf || choices.size() >= MOST) choices.clear();
        choicesOf = stamp;
        Choice known = choices.get(ids);
        if (known != null) return known.ids;
        Choice choice = new Choice();
        choices.put(ids, choice);
        run(() -> choice.ids = fullest(textures, c, ids, most));
        return choice.ids;
    }

    private static List<String> fullest(Thumbnails textures, Category c, List<String> ids, int most) {
        Map<String, Integer> filled = new HashMap<String, Integer>();
        List<String> out = new ArrayList<String>();
        for (String id : ids.subList(0, Math.min(MOST_COMPARED, ids.size()))) {
            Thumbnail t = textures.picture(Policy.DISABLED, c, id);
            if (t == null || t.filled() == 0) continue;
            filled.put(id, t.filled());
            out.add(id);
        }
        List<String> best = new ArrayList<String>(out);
        best.sort(Comparator.comparing(id -> -filled.get(id)));
        out.retainAll(new HashSet<String>(best.subList(0, Math.min(most, best.size()))));
        return out;
    }

    /** The picture before until a new one is ready, or null when there is none. */
    Image of(Category c, String id) {
        if (profile != now.get()) {
            profile = now.get();
            policy = Policy.of(profile);
        }
        TextureKey key = new TextureKey(c, id);
        if (entries.size() >= MOST && !entries.containsKey(key)) entries.clear();
        Entry e = entries.computeIfAbsent(key, k -> new Entry());
        Appearance look = policy.appearanceFor(key);
        boolean plain = policy.removeTint(c);
        int stamp = textures.stamp();
        if (look.equals(e.look) && e.stamp == stamp && e.plain == plain) return e.image;
        e.look = look;
        e.stamp = stamp;
        e.plain = plain;
        Policy of = policy;
        run(() -> {
            Thumbnail t = textures.picture(of, c, id);
            e.image = t == null ? null : image(t.at(new float[Chroma.MAX_SPEED + 1]));
        });
        return e.image;
    }

    private void run(Runnable work) {
        worker.execute(() -> {
            try {
                work.run();
            } catch (RuntimeException | OutOfMemoryError error) {
                errors.accept(error);
            }
        });
    }

    private static Image image(PixelBuffer.Heap img) {
        if (img.height() == img.width()) return new Image(img.width(), img.height(), img.argb());
        int[] face = new int[FACE * FACE];
        for (int i = 0; i < face.length; i++) face[i] = img.getArgb(i % FACE + (img.width() - FACE) / 2, i / FACE);
        return new Image(FACE, FACE, face);
    }
}

package dev.albedo.core.menu;

import dev.albedo.core.Albedo;
import dev.albedo.core.Category;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.Rule;
import dev.albedo.core.texture.Thumbnails;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

final class Owners {
    private static final class Found {
        final Map<String, Integer> textures;
        final Set<String> idle;
        final List<Rule> rules;
        final int stamp;
        final List<List<String>> ids = new ArrayList<List<String>>();
        final List<List<String>> shadowedIds = new ArrayList<List<String>>();
        final List<Boolean> seeThrough = new ArrayList<Boolean>();
        final int[] shadowedBy;
        final boolean[] multiBlocker;

        Found(Thumbnails pictures, Category c, Map<String, Integer> textures, Set<String> idle, List<Rule> rules, int stamp) {
            this.textures = textures;
            this.idle = idle;
            this.rules = rules;
            this.stamp = stamp;
            int count = rules.size();
            this.shadowedBy = new int[count];
            this.multiBlocker = new boolean[count];
            Arrays.fill(shadowedBy, -1);
            int[][] by = null;
            for (int i = 0; i <= count; i++) ids.add(new ArrayList<String>());
            for (int i = 0; i < count; i++) shadowedIds.add(new ArrayList<String>());
            for (String id : textures.keySet()) {
                if (idle.contains(id)) continue;
                int owner = 0;
                while (owner < count && !rules.get(owner).matches(id)) owner++;
                ids.get(owner).add(id);
                for (int j = owner + 1; j < count; j++) {
                    if (!rules.get(j).matches(id)) continue;
                    shadowedIds.get(j).add(id);
                    if (by == null) by = new int[count][];
                    if (by[j] == null) by[j] = new int[count];
                    by[j][owner]++;
                }
            }
            if (by != null) {
                for (int j = 0; j < count; j++) {
                    if (by[j] == null) continue;
                    int best = -1, bestCount = 0;
                    for (int o = 0; o < j; o++) {
                        if (by[j][o] > bestCount) {
                            bestCount = by[j][o];
                            best = o;
                        }
                    }
                    shadowedBy[j] = best;
                    multiBlocker[j] = bestCount < shadowedIds.get(j).size();
                }
            }
            for (List<String> some : ids) seeThrough.add(pictures.seeThrough(c, some));
        }
    }

    private final Albedo mod;
    private final Thumbnails pictures;
    private final Map<Category, Found> found = new EnumMap<Category, Found>(Category.class);

    Owners(Albedo mod) {
        this.mod = mod;
        pictures = mod.thumbnails();
    }

    private Found of(Profile p, Category c) {
        Found f = found.get(c);
        Map<String, Integer> textures = mod.catalog(c);
        Set<String> idle = mod.idle(c, p.get(c));
        List<Rule> rules = p.get(c).rules();
        if (f != null && f.textures == textures && f.stamp == pictures.stamp()
                && (f.idle == idle || f.idle.isEmpty() && idle.isEmpty())
                && (f.rules == rules || samePatterns(f.rules, rules))) {
            return f;
        }
        f = new Found(pictures, c, textures, idle, rules, pictures.stamp());
        found.put(c, f);
        return f;
    }

    private static boolean samePatterns(List<Rule> a, List<Rule> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) if (!a.get(i).patterns().equals(b.get(i).patterns())) return false;
        return true;
    }

    List<String> textures(Profile p, Category c, int exception) {
        Found f = of(p, c);
        return f.ids.get(exception < 0 ? f.ids.size() - 1 : exception);
    }

    boolean seeThrough(Profile p, Category c, int exception) {
        Found f = of(p, c);
        return f.seeThrough.get(exception < 0 ? f.ids.size() - 1 : exception);
    }

    int shadowed(Profile p, Category c, int exception) {
        Found f = of(p, c);
        return exception < 0 || exception >= f.shadowedIds.size() ? 0 : f.shadowedIds.get(exception).size();
    }

    int shadowedBy(Profile p, Category c, int exception) {
        Found f = of(p, c);
        return exception < 0 || exception >= f.shadowedBy.length ? -1 : f.shadowedBy[exception];
    }

    boolean hasMultipleBlockers(Profile p, Category c, int exception) {
        Found f = of(p, c);
        return exception >= 0 && exception < f.multiBlocker.length && f.multiBlocker[exception];
    }

    boolean matchesTexture(Profile p, Category c, int exception, String query) {
        Found f = of(p, c);
        if (exception < 0 || exception >= f.shadowedIds.size()) return false;
        String q = query.toLowerCase(Locale.ROOT);
        boolean withNamespace = q.indexOf(':') >= 0;
        boolean withSpace = q.indexOf(' ') >= 0;
        for (String id : f.ids.get(exception)) if (matchesId(id, q, withNamespace, withSpace)) return true;
        for (String id : f.shadowedIds.get(exception)) if (matchesId(id, q, withNamespace, withSpace)) return true;
        return false;
    }

    private static boolean matchesId(String id, String q, boolean withNamespace, boolean withSpace) {
        String name = (withNamespace ? id : TextureFilter.shortId(id)).toLowerCase(Locale.ROOT);
        return name.contains(q) || withSpace && name.replace('_', ' ').contains(q);
    }
}

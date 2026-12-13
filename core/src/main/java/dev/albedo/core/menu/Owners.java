package dev.albedo.core.menu;

import dev.albedo.core.Albedo;
import dev.albedo.core.Category;
import dev.albedo.core.Colors;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.Rule;
import dev.albedo.core.texture.PixelTransformer;
import dev.albedo.core.texture.Thumbnails;
import dev.albedo.settingsui.api.Swatch;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Which exception each loaded texture belongs to, found again only when the textures or the exceptions change. */
final class Owners {
    private static final class Found {
        final Map<String, Integer> textures;
        final List<Rule> rules;
        final int stamp;
        /** For each exception, and at last those without one. */
        final List<List<String>> ids = new ArrayList<List<String>>();
        final List<Boolean> seeThrough = new ArrayList<Boolean>();

        Found(Thumbnails pictures, Category c, Map<String, Integer> textures, List<Rule> rules, int stamp) {
            this.textures = textures;
            this.rules = rules;
            this.stamp = stamp;
            for (int i = 0; i <= rules.size(); i++) ids.add(new ArrayList<String>());
            for (String id : textures.keySet()) {
                int owner = 0;
                while (owner < rules.size() && !rules.get(owner).matches(id)) owner++;
                ids.get(owner).add(id);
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
        List<Rule> rules = p.get(c).rules();
        if (f != null && f.textures == textures && f.stamp == pictures.stamp() && (f.rules == rules || samePatterns(f.rules, rules))) return f;
        f = new Found(pictures, c, textures, rules, pictures.stamp());
        found.put(c, f);
        return f;
    }

    private static boolean samePatterns(List<Rule> a, List<Rule> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) if (!a.get(i).patterns().equals(b.get(i).patterns())) return false;
        return true;
    }

    /** The textures that an exception changes, or with the index -1 those that have the look of their place. */
    List<String> textures(Profile p, Category c, int exception) {
        Found f = of(p, c);
        return f.ids.get(exception < 0 ? f.ids.size() - 1 : exception);
    }

    /** Whether one of them has see-through parts that a look can change. */
    boolean seeThrough(Profile p, Category c, int exception) {
        Found f = of(p, c);
        return f.seeThrough.get(exception < 0 ? f.ids.size() - 1 : exception);
    }

    /** The color of the first texture now. */
    Swatch color(Profile p, Category c, int exception) {
        List<String> ids = textures(p, c, exception);
        return ids.isEmpty() ? Swatch.EMPTY : color(p, c, ids.get(0));
    }

    Swatch color(Profile p, Category c, String id) {
        Appearance look = p.get(c).lookOf(p.get(c).ruleFor(id));
        Integer average = mod.catalog(c).get(id);
        if (look.mode() == Appearance.Mode.HIDDEN) return Swatch.HIDDEN;
        if (average == null) return Swatch.EMPTY;
        int now = PixelTransformer.preview(look, average, null);
        return Colors.alpha(now) == 0 ? Swatch.HIDDEN : Swatch.of(now);
    }
}

package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.Glob;
import dev.albedo.core.config.CategorySettings;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.Rule;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/** The textures that a player can give to an exception, found by a part of their name, by a name with {@code *}, or by a regular expression. */
public final class TextureFilter {
    /** One texture, or all that a pattern covers. */
    public static final class Found {
        private final Category category;
        private final String pattern;
        private final String id;
        private final int count;
        private final int average;
        private final String owner;
        private final String particle;

        private Found(Category category, String pattern, String id, int count, int average, String owner, String particle) {
            this.category = category;
            this.pattern = pattern;
            this.id = id;
            this.count = count;
            this.average = average;
            this.owner = owner;
            this.particle = particle;
        }

        public Category category() { return category; }

        /** What the exception keeps, which is also the name in the list. */
        public String pattern() { return pattern; }

        /** The texture, or the first one that the pattern covers, or null when there is none. */
        public String id() { return id; }

        /** How many textures the pattern covers; 0 also for one that nothing recolors now, such as the bits of a block while they are vanilla. */
        public int count() { return count; }

        /** Whether it is a pattern for several textures. */
        public boolean all() { return id == null || !pattern.equals(shortId(id)); }

        /** The average color of the first texture in the resource packs. */
        public int average() { return average; }

        /** The name of the exception that a single texture is in, or null. */
        public String owner() { return owner; }

        /** The particle that draws these textures under another name, or null. */
        public String particle() { return particle; }
    }

    private final Function<Category, Map<String, Integer>> catalog;
    private final Function<Profile, Set<String>> idle;

    private List<Found> found;
    private List<Category> places;
    private String text;
    private List<List<Rule>> rules;
    private List<Map<String, Integer>> seen;
    private Set<String> still;

    /**
     * @param catalog the loaded textures of a category with their average colors, as the same object until they change
     * @param idle the textures of particles that no look reaches in a profile, as the same object until they change
     */
    public TextureFilter(Function<Category, Map<String, Integer>> catalog, Function<Profile, Set<String>> idle) {
        this.catalog = catalog;
        this.idle = idle;
    }

    /**
     * What fits the text, with the patterns for several textures first and then each texture; all textures for no text,
     * and none for an expression with a {@link Glob#problem}.
     */
    public List<Found> find(Profile p, List<Category> in, String typed) {
        String q = toPattern(typed);
        List<List<Rule>> nowRules = new ArrayList<List<Rule>>();
        List<Map<String, Integer>> nowSeen = new ArrayList<Map<String, Integer>>();
        for (Category c : in) {
            nowRules.add(p.get(c).rules());
            nowSeen.add(catalog.apply(c));
        }
        Set<String> nowStill = idle.apply(p);
        if (found != null && q.equals(text) && in.equals(places) && nowStill == still && same(nowSeen, seen) && nowRules.equals(rules)) return found;
        text = q;
        places = new ArrayList<Category>(in);
        rules = nowRules;
        seen = nowSeen;
        still = nowStill;
        List<Found> all = new ArrayList<Found>(), single = new ArrayList<Found>(), rest = new ArrayList<Found>();
        for (int i = 0; i < in.size() && Glob.problem(q) == null; i++) search(in.get(i), p.get(in.get(i)), nowSeen.get(i), q, all, single, rest);
        single.sort((a, b) -> fit(a.pattern, q) - fit(b.pattern, q));
        all.addAll(single);
        all.addAll(rest);
        return found = Collections.unmodifiableList(all);
    }

    private static boolean same(List<Map<String, Integer>> a, List<Map<String, Integer>> b) {
        for (int i = 0; i < a.size(); i++) if (i >= b.size() || a.get(i) != b.get(i)) return false;
        return a.size() == b.size();
    }

    private void search(Category c, CategorySettings cs, Map<String, Integer> textures, String q, List<Found> all, List<Found> single,
                        List<Found> rest) {
        boolean typedPattern = isPattern(q);
        if (!q.isEmpty()) {
            Found f = covered(c, textures, typedPattern ? q : "*" + q + "*", null, still);
            if (f.id != null && (typedPattern || f.count > 1)) all.add(f);
        }
        if (c == Category.PARTICLES && !typedPattern) {
            ParticleNames.find(q).forEach((pattern, name) -> {
                Found f = covered(c, textures, pattern, name, still);
                if (f.count > 0) (name.equals(q) || name.endsWith("_" + q) ? all : rest).add(f);
            });
        }
        Glob glob = typedPattern ? Glob.compile(q) : null;
        for (Map.Entry<String, Integer> e : textures.entrySet()) {
            String id = e.getKey(), name = shortId(id);
            if (glob == null ? !name.contains(q) : !glob.matches(id)) continue;
            Rule owner = cs.ruleFor(id);
            single.add(new Found(c, name, id, idle(c, id, still) ? 0 : 1, e.getValue(), owner == null ? null : owner.displayName(), null));
        }
    }

    /** What a pattern covers, such as one that an exception has. */
    public Found covered(Profile p, Category c, String pattern) {
        return covered(c, catalog.apply(c), pattern, null, idle.apply(p));
    }

    private static Found covered(Category c, Map<String, Integer> textures, String pattern, String particle, Set<String> still) {
        Glob glob = Glob.compile(pattern);
        String first = null;
        int count = 0;
        for (String id : textures.keySet()) {
            if (!glob.matches(id)) continue;
            if (first == null) first = id;
            if (!idle(c, id, still)) count++;
        }
        return new Found(c, pattern, first, count, first == null ? 0 : textures.get(first), null, particle);
    }

    private static boolean idle(Category c, String id, Set<String> still) { return c == Category.PARTICLES && still.contains(id); }

    /** The whole name first, then the names that start with the text, then the others. */
    private static int fit(String name, String q) { return name.equals(q) ? 0 : name.startsWith(q) ? 1 : 2; }

    private static boolean isPattern(String q) { return Glob.isRegex(q) || q.indexOf('*') >= 0 || q.indexOf('?') >= 0; }

    /** What an exception keeps for typed text: small letters without the name of the game, or a regular expression as it is. */
    public static String toPattern(String typed) {
        return Glob.isRegex(typed) ? typed.trim() : shortId(typed.trim().toLowerCase(Locale.ROOT));
    }

    /** The name of a texture without that of the game; a mod keeps its own. */
    public static String shortId(String id) { return id.startsWith("minecraft:") ? id.substring("minecraft:".length()) : id; }
}

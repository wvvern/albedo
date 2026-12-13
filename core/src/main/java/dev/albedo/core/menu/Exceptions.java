package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.Colors;
import dev.albedo.core.Glob;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.CategorySettings;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.Rule;
import dev.albedo.core.texture.PixelTransformer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;

/** The textures with a look of their own, which are groups of a category in the config. A higher one wins. */
public final class Exceptions {
    /** The color of a new exception as long as it has no texture. */
    private static final int GRAY = 0xFF8C8C8C;
    /** What a new exception sets where its place has no look to take over. */
    private static final EnumSet<Appearance.Field> TINT = EnumSet.of(Appearance.Field.MODE, Appearance.Field.COLOR, Appearance.Field.DETAIL,
            Appearance.Field.KEEP_COLORS, Appearance.Field.KEEP_LIGHT);

    /** An exception in a profile. */
    public static final class At {
        private final Profile profile;
        private final Category category;
        private final int index;

        public At(Profile profile, Category category, int index) {
            this.profile = profile;
            this.category = category;
            this.index = index;
        }

        public Profile profile() { return profile; }

        public Category category() { return category; }

        public int index() { return index; }

        public CategorySettings place() { return profile.get(category); }

        public Rule rule() { return place().rules().get(index); }

        public At with(Rule next) { return new At(profile.with(category, place().withRule(index, next)), category, index); }

        public Profile removed() { return profile.with(category, place().withoutRule(index)); }

        Profile movedTo(int to) {
            CategorySettings cs = place().withoutRule(index);
            return profile.with(category, cs.withRuleAt(to, rule()));
        }

        /** A copy with the same look comes after it, for other textures. */
        Profile copied() { return profile.with(category, place().withRuleAt(index + 1, rule())); }
    }

    private Exceptions() {}

    /** A new exception above the others, which gets its name and its color with its first texture. */
    public static At added(Profile p, Category c) {
        CategorySettings cs = p.get(c);
        return new At(p.with(c, cs.withRuleAt(0, started(cs, GRAY))), c, 0);
    }

    /** It starts with the style of its place, or with Tint where that is none that shows. */
    private static Rule started(CategorySettings cs, int color) {
        Appearance.Mode style = cs.style();
        List<String> none = Collections.emptyList();
        if (style == Appearance.Mode.ORIGINAL || style == Appearance.Mode.HIDDEN) {
            return new Rule("", none, Appearance.of(Appearance.Mode.RECOLOR).withColor(color), TINT);
        }
        return new Rule("", none, Appearance.of(style).withColor(color), EnumSet.of(Appearance.Field.MODE, Appearance.Field.COLOR));
    }

    /**
     * Adds a texture or a pattern. The first one gives a new exception its name, its category and the color that the texture has now.
     *
     * @param to the category of the texture, which only an exception without textures can change to
     * @param id the first texture that the pattern covers, or null
     * @param average the average color of that texture in the resource packs
     */
    public static At withTexture(At at, Category to, String pattern, String id, int average) {
        Rule rule = at.rule();
        if (!rule.patterns().isEmpty()) {
            if (to != at.category) throw new IllegalArgumentException("an exception of " + at.category + " has no texture of " + to);
            return new At(at.profile.with(to, at.place().withPatternIn(at.index, pattern)), to, at.index);
        }
        if (id != null && rule.equals(started(at.place(), GRAY).withName(rule.name()))) {
            CategorySettings place = at.profile.get(to);
            rule = started(place, colorNow(place, id, average)).withName(rule.name());
        }
        if (rule.name().isEmpty()) rule = rule.withName(nameOf(pattern));
        Profile without = at.removed();
        int index = to == at.category ? at.index : 0;
        Profile next = without.with(to, without.get(to).withRuleAt(index, rule));
        return new At(next.with(to, next.get(to).withPatternIn(index, pattern)), to, index);
    }

    public static At withoutTexture(At at, String pattern) {
        List<String> left = new ArrayList<String>(at.rule().patterns());
        left.remove(pattern);
        return at.with(at.rule().withPatterns(left));
    }

    private static int colorNow(CategorySettings place, String id, int average) {
        int now = PixelTransformer.preview(place.lookOf(place.ruleFor(id)), average, null);
        return Colors.alpha(now) == 0 ? average | 0xFF000000 : now;
    }

    /** The exception whose look a texture has, or null. */
    public static Rule owner(Profile p, Category c, String id) { return p.get(c).ruleFor(id); }

    /** The name for a texture id or a pattern, such as "Creeper" for "minecraft:creeper/creeper", or "" for one that has no words of its own. */
    public static String nameOf(String pattern) {
        if (Glob.isRegex(pattern)) return "";
        String name = pattern.substring(pattern.lastIndexOf('/') + 1);
        name = name.substring(name.indexOf(':') + 1).replace("*", "").replace("?", "").replace('_', ' ').trim();
        return name.isEmpty() ? "" : Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }

    /** The index in {@code base} of each exception of {@code now}, or -1 for a new one: the same one, else the same textures, else the same name. */
    static int[] pairs(List<Rule> now, List<Rule> base) {
        int[] out = new int[now.size()];
        Arrays.fill(out, -1);
        boolean[] taken = new boolean[base.size()];
        for (int pass = 0; pass < 3; pass++) {
            for (int i = 0; i < out.length; i++) {
                for (int b = 0; b < taken.length && out[i] < 0; b++) {
                    if (taken[b] || !alike(now.get(i), base.get(b), pass)) continue;
                    out[i] = b;
                    taken[b] = true;
                }
            }
        }
        return out;
    }

    private static boolean alike(Rule a, Rule b, int pass) {
        if (pass == 0) return a.equals(b);
        if (pass == 1) return !a.patterns().isEmpty() && a.patterns().equals(b.patterns());
        return !a.name().isEmpty() && a.name().equals(b.name());
    }

    /** The exception of the base profile that this one was, or null. */
    public static Rule base(At at, Profile base) {
        List<Rule> was = base.get(at.category).rules();
        int b = pairs(at.place().rules(), was)[at.index];
        return b < 0 ? null : was.get(b);
    }
}
